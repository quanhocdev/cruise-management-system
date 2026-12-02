
package com.project.chat.service.chat;

import com.google.api.gax.rpc.ApiException;

import com.project.chat.dto.chat.ChatMessageRequest;
import com.project.chat.dto.chat.ChatMessageResponse;
import com.project.chat.dto.chat.ChatSessionRequest;
import com.project.chat.dto.chat.ChatWelcomeResponse;

import com.project.chat.model.BotConversation;
import com.project.chat.model.enums.BotMessageSender;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final DialogflowClientService dialogflowClientService;
    private final DialogflowSuggestionService dialogflowSuggestionService;
    private final BotChatService botChatService;

    public ChatService(
            DialogflowClientService dialogflowClientService,
            DialogflowSuggestionService dialogflowSuggestionService,
            BotChatService botChatService) {

        this.dialogflowClientService = dialogflowClientService;
        this.dialogflowSuggestionService = dialogflowSuggestionService;
        this.botChatService = botChatService;
    }

    /**
     * Mở chatbot.
     * Không tạo conversation và không lưu welcome message.
     */
    public ChatWelcomeResponse openChat(
            ChatSessionRequest request,
            UUID userId) {

        try {
            String requestedSessionId = request == null
                    ? null
                    : request.sessionId();

            log.info("[CHAT WELCOME] Opening chat for user: {}, session: {}",
                    userId, requestedSessionId);

            DialogflowClientService.DialogflowResult result = dialogflowClientService.detectWelcomeIntent(
                    requestedSessionId);

            List<String> suggestions = dialogflowSuggestionService.getRandomSuggestions();

            return new ChatWelcomeResponse(
                    result.message(),
                    result.sessionId(),
                    result.intentName(),
                    suggestions);

        } catch (IllegalArgumentException ex) {
            log.error("[CHAT WELCOME] Invalid session information", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin phiên hội thoại không hợp lệ");

        } catch (IllegalStateException ex) {
            log.error("[CHAT WELCOME] Invalid suggestion configuration", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể tải câu gợi ý từ cấu hình Dialogflow");

        } catch (ApiException ex) {
            log.error("[CHAT WELCOME] Dialogflow API error", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối đến dịch vụ chatbot");
        }
    }

    /**
     * Gửi câu hỏi đến Dialogflow.
     * Chỉ lưu lịch sử nếu Webhook xác nhận có kết quả nghiệp vụ hợp lệ.
     */
    public ChatMessageResponse sendMessage(
            ChatMessageRequest request,
            UUID userId) {

        if (request == null
                || request.message() == null
                || request.message().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nội dung câu hỏi không được để trống");
        }

        if (request.sessionId() == null
                || request.sessionId().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Session ID không được để trống");
        }

        try {
            String message = request.message().trim();

            log.info("[CHAT MESSAGE] User {} sent a message", userId);

            // Gọi Dialogflow trước, chưa lưu database.
            DialogflowClientService.DialogflowResult result = dialogflowClientService.detectIntent(
                    message,
                    request.sessionId());

            log.info("[CHAT MESSAGE] Intent: {}, shouldSave: {}",
                    result.intentName(),
                    result.shouldSave());

            // Chỉ lưu khi Webhook xác nhận kết quả nghiệp vụ hợp lệ.
            if (result.shouldSave()) {

                BotConversation conversation = botChatService.getOrCreateConversation(
                        userId,
                        result.sessionId());

                // Lưu câu hỏi USER.
                botChatService.saveMessage(
                        conversation,
                        BotMessageSender.USER,
                        message,
                        result.intentName());

                // Lưu câu trả lời BOT.
                botChatService.saveMessage(
                        conversation,
                        BotMessageSender.BOT,
                        result.message(),
                        result.intentName());

                log.info("[CHAT MESSAGE] Conversation history saved");
            } else {
                log.info("[CHAT MESSAGE] Skipped saving conversation history");
            }

            return new ChatMessageResponse(
                    result.message(),
                    result.sessionId(),
                    result.intentName());

        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin phiên hội thoại không hợp lệ");

        } catch (ApiException ex) {
            log.error("[CHAT MESSAGE] Dialogflow API error", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối đến dịch vụ chatbot");
        }
    }
}
