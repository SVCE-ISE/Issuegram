const functions = require("@google-cloud/functions-framework");
const { initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();
const messaging = getMessaging();

const STATUS_HEADINGS = {
  Open: "Report Opened",
  Acknowledged: "Report Acknowledged",
  Assigned: "Report Assigned",
  InProgress: "Work In Progress",
  Resolved: "Report Resolved",
  Reopened: "Report Reopened",
};

function parseReplyPayload(rawSender, rawMessage) {
  const explicitSender = String(rawSender || "").trim();
  const messageText = String(rawMessage || "").trim();
  if (explicitSender) {
    const prefix = `${explicitSender}:`;
    const body = messageText.startsWith(prefix)
      ? messageText.slice(prefix.length).trim()
      : messageText;
    return { senderName: explicitSender, replyBody: body || messageText };
  }
  const colonIdx = messageText.indexOf(":");
  if (colonIdx > 0 && colonIdx <= 40) {
    const parsedSender = messageText.slice(0, colonIdx).trim();
    const parsedBody = messageText.slice(colonIdx + 1).trim();
    if (parsedSender && parsedBody) {
      return { senderName: parsedSender, replyBody: parsedBody };
    }
  }
  return { senderName: "", replyBody: messageText };
}

/**
 * Cloud Functions (Gen 2) Eventarc trigger for `notifications/{notifId}` creation.
 * Dispatches a high-priority Android FCM push notification immediately so the
 * recipient gets real-time alerts even when the app is closed or screen is off.
 */
functions.cloudEvent("sendIssueStatusPush", async (cloudEvent) => {
  const subject = String(cloudEvent.subject || cloudEvent.document || "");
  const match = subject.match(/documents\/notifications\/([^/]+)$/);
  const notifId = match ? match[1].trim() : "";
  if (!notifId) {
    console.warn("Could not extract notifId from CloudEvent subject:", subject);
    return;
  }

  const notifDoc = await db.collection("notifications").doc(notifId).get();
  if (!notifDoc.exists) return;

  const data = notifDoc.data();
  if (!data || !data.userId) return;
  if (data.actorId && data.actorId === data.userId) return;

  const userRef = db.collection("users").doc(String(data.userId));
  const userDoc = await userRef.get();
  const fcmToken = userDoc.get("fcmToken");
  if (!fcmToken || typeof fcmToken !== "string") {
    console.log(`No fcmToken registered for user ${data.userId}; skipping push.`);
    return;
  }

  const ticketId = String(data.ticketId || "").replace(/^#/, "").trim();
  const kind = String(data.kind || "Status");
  const isReply = kind.toLowerCase() === "reply";
  const rawStatus = String(data.status || "Open");
  const statusHeading = STATUS_HEADINGS[rawStatus] || `Report ${rawStatus}`;
  const issueTitle = String(data.issueTitle || data.title || "").trim();
  const rawDetail = String(data.message || "").trim();

  const { senderName, replyBody } = isReply
    ? parseReplyPayload(data.senderName, rawDetail)
    : { senderName: "", replyBody: "" };

  const title = isReply
    ? senderName || "New reply"
    : statusHeading;

  const body = isReply
    ? replyBody || issueTitle || "New reply on your report"
    : issueTitle || rawDetail.replace(/^Status updated:\s*/i, "") || "Your report was updated";

  try {
    // High-priority data-only FCM message so Android ALWAYS invokes
    // IssuegramMessagingService.onMessageReceived() (even when backgrounded/killed),
    // enforcing signed-in user / actorId / targetUserId checks and clean formatting.
    const messageId = await messaging.send({
      token: fcmToken,
      android: {
        priority: "high",
        ttl: 3600 * 1000,
      },
      data: {
        notifId,
        kind,
        ticketId,
        status: rawStatus,
        senderName,
        userId: String(data.userId || ""),
        actorId: String(data.actorId || ""),
        issueTitle,
        title,
        body,
        message: isReply ? replyBody || rawDetail : rawDetail,
      },
    });
    console.log(`Sent FCM push ${messageId} for notification ${notifId} to user ${data.userId}`);
  } catch (err) {
    const code = err?.code || "";
    if (
      code === "messaging/registration-token-not-registered" ||
      code === "messaging/invalid-registration-token" ||
      code === "messaging/invalid-argument"
    ) {
      await userRef.update({ fcmToken: FieldValue.delete() }).catch(() => {});
      console.log(`Removed invalid/stale fcmToken (${code}) for user ${data.userId}`);
    } else {
      console.error("Failed to send FCM push:", err);
      throw err;
    }
  }
});
