const functions = require("@google-cloud/functions-framework");
const { initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const STATUS_LABELS = {
  Open: "Open",
  Acknowledged: "Acknowledged",
  Assigned: "Assigned",
  InProgress: "In Progress",
  Resolved: "Resolved",
  Reopened: "Reopened",
};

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

  const db = getFirestore();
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
  const kind = String(data.kind || "StatusUpdate");
  const isReply = kind.toLowerCase() === "reply";
  const rawStatus = String(data.status || "Open");
  const statusLabel = STATUS_LABELS[rawStatus] || rawStatus;
  const issueTitle = String(data.issueTitle || data.title || ticketId || "Issuegram");
  const detail = String(data.message || issueTitle || "Your issue was updated");

  const title = isReply
    ? ticketId
      ? `New reply · #${ticketId}`
      : "New reply on your report"
    : `Issuegram · ${statusLabel}`;

  const body = isReply
    ? detail
    : ticketId
      ? `#${ticketId}: ${detail}`
      : detail;

  try {
    // High-priority data-only FCM message so Android ALWAYS invokes
    // IssuegramMessagingService.onMessageReceived() (even when backgrounded/killed),
    // enforcing signed-in user / actorId / targetUserId checks and proper status formatting.
    const messageId = await getMessaging().send({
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
        statusLabel,
        userId: String(data.userId || ""),
        actorId: String(data.actorId || ""),
        issueTitle,
        title,
        body,
        message: detail,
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
