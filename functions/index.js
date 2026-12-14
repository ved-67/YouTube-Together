const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

exports.notifyNewMessage = onDocumentCreated(
  "conversations/{conversationId}/messages/{messageId}",
  async (event) => {
    const data = event.data && event.data.data();
    if (!data || !data.text) return;
    const sender = String(data.senderName || "New message").slice(0, 40);
    const body = String(data.text).slice(0, 120);
    await getMessaging().send({
      topic: "youtuba_messages",
      notification: { title: sender, body },
      data: { title: sender, body },
      android: { priority: "high", notification: { channelId: "messages" } }
    });
  }
);