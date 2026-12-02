// src/modules/chat/hooks/useChat.js

import { useCallback, useRef, useState } from "react";
import chatService from "../services/chatService";

const createSessionId = () => {
  if (globalThis.crypto?.randomUUID) {
    return globalThis.crypto.randomUUID();
  }

  return `chat-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
};

const createMessage = (text, isUser, suggestions = []) => ({
  id: `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`,
  text,
  isUser,
  suggestions,
});

// Chuyển DTO từ backend thành format message mà giao diện đang sử dụng
const mapHistoryMessage = (message) => ({
  id: message.id,
  text: message.content,
  isUser: message.senderType === "USER",
  suggestions: [],
});

export default function useChat() {
  const sessionIdRef = useRef(createSessionId());
  const welcomeLoadedRef = useRef(false);
  const welcomeRequestRef = useRef(null);
  const messageRequestRef = useRef(false);

  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState("");
  const [isLoadingWelcome, setIsLoadingWelcome] = useState(false);
  const [isSending, setIsSending] = useState(false);
  const [error, setError] = useState("");

  const openChat = useCallback(async () => {
    if (welcomeLoadedRef.current) return;

    if (welcomeRequestRef.current) {
      return welcomeRequestRef.current;
    }

    setError("");
    setIsLoadingWelcome(true);

    const request = (async () => {
      try {
        // 1. Kiểm tra các conversation đã lưu của user
        const conversations = await chatService.getConversations();

        if (!Array.isArray(conversations)) {
          throw new Error("Danh sách conversation không hợp lệ.");
        }

        // 2. Nếu đã có conversation, khôi phục conversation mới nhất
        if (conversations.length > 0) {
          const latestConversation = conversations[0];

          sessionIdRef.current = latestConversation.sessionId;

          const history = await chatService.getConversationMessages(
            latestConversation.id,
          );

          const historyMessages = Array.isArray(history?.messages)
            ? history.messages.map(mapHistoryMessage)
            : [];

          if (historyMessages.length > 0) {
            setMessages(historyMessages);
            welcomeLoadedRef.current = true;
            return;
          }

          // Conversation tồn tại nhưng chưa có tin nhắn:
          // tiếp tục sử dụng sessionId hiện tại để gọi welcome.
        }

        // 3. Chưa có lịch sử thì mở phiên Dialogflow mới
        const response = await chatService.openChat(sessionIdRef.current);

        if (!response?.message) {
          throw new Error("Backend chưa trả về lời chào.");
        }

        sessionIdRef.current = response.sessionId || sessionIdRef.current;

        setMessages([
          createMessage(
            response.message,
            false,
            Array.isArray(response.suggestions) ? response.suggestions : [],
          ),
        ]);

        welcomeLoadedRef.current = true;
      } catch (err) {
        console.error("[CHAT] Không thể khôi phục hội thoại:", err);

        setError(
          err.response?.status === 401
            ? "Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại."
            : "Chưa thể tải lịch sử hội thoại. Vui lòng thử mở lại khung chat.",
        );
      } finally {
        welcomeRequestRef.current = null;
        setIsLoadingWelcome(false);
      }
    })();

    welcomeRequestRef.current = request;
    return request;
  }, []);

  const sendMessage = useCallback(async (value) => {
    const message = value.trim();

    if (!message || messageRequestRef.current) return;

    messageRequestRef.current = true;
    setIsSending(true);
    setError("");

    setMessages((current) => [...current, createMessage(message, true)]);

    setInput("");

    try {
      const response = await chatService.sendMessage(
        message,
        sessionIdRef.current,
      );

      sessionIdRef.current = response.sessionId || sessionIdRef.current;

      setMessages((current) => [
        ...current,
        createMessage(
          response.message || "Xin lỗi, tôi chưa có câu trả lời phù hợp.",
          false,
        ),
      ]);
    } catch (err) {
      const errorMessage =
        err.response?.status === 401
          ? "Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại."
          : "Hiện tại chưa thể kết nối với trợ lý du lịch. Bạn vui lòng thử lại nhé.";

      setMessages((current) => [
        ...current,
        createMessage(errorMessage, false),
      ]);
    } finally {
      messageRequestRef.current = false;
      setIsSending(false);
    }
  }, []);

  const retryWelcome = useCallback(() => {
    return openChat();
  }, [openChat]);

  return {
    messages,
    input,
    setInput,
    isLoadingWelcome,
    isSending,
    error,
    openChat,
    sendMessage,
    retryWelcome,
  };
}
