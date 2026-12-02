const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

exports.sendIssueStatusPush = onDocumentCreated("notifications/{notifId}", async (event) => {
  const data = event.data?.data();
  if (!data || !data.userId) return;
  if (data.actorId && data.actorId === data.userId) return;

  const userRef = getFirestore().collection("users").doc(data.userId);
  const userDoc = await userRef.get();
  const fcmToken = userDoc.get("fcmToken");
  if (!fcmToken) return;

  const ticketId = String(data.ticketId || "").trim();
  const detail = data.message || data.issueTitle || "Your issue was updated";
  const body = ticketId ? `${ticketId}: ${detail}` : detail;

  try {
    await getMessaging().send({
      token: fcmToken,
      notification: {
        title: `Issuegram: ${data.status || "Status Updated"}`,
        body,
      },
      data: {
        ticketId,
        status: String(data.status || ""),
        userId: String(data.userId || ""),
        actorId: String(data.actorId || ""),
        issueTitle: String(data.issueTitle || data.title || ""),
        message: String(detail),
      },
    });
  } catch (err) {
    const code = err?.code || "";
    if (
      code === "messaging/registration-token-not-registered" ||
      code === "messaging/invalid-registration-token"
    ) {
      await userRef.update({ fcmToken: FieldValue.delete() }).catch(() => {});
    } else {
      throw err;
    }
  }
});
