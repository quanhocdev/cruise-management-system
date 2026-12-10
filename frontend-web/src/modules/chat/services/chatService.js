// src/modules/chat/services/chatService.js

import api from "../../../api/axios";

const chatService = {
  // Mở chatbot và nhận lời chào từ Dialogflow
  async openChat(sessionId) {
    const response = await api.post("/chat/welcome", {
      sessionId,
    });

    return response.data;
  },

  // Gửi tin nhắn đến Dialogflow
  async sendMessage(message, sessionId) {
    const response = await api.post("/chat/message", {
      message,
      sessionId,
    });

    return response.data;
  },

  // Lấy danh sách conversation của user hiện tại
  async getConversations() {
    const response = await api.get("/chat/bot/conversations");

    return response.data;
  },

  // Lấy lịch sử tin nhắn của một conversation
  async getConversationMessages(conversationId) {
    const response = await api.get(
      `/chat/bot/conversations/${conversationId}/messages`,
    );

    return response.data;
  },
};

export default chatService;
