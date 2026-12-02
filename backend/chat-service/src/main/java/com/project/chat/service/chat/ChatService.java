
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;

@Service
public class ChatService {

    private final DialogflowClientService dialogflowClientService;
    private final DialogflowSuggestionService dialogflowSuggestionService;
    private final BotChatService botChatService;

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    public ChatService(
            DialogflowClientService dialogflowClientService,
            DialogflowSuggestionService dialogflowSuggestionService,
            BotChatService botChatService) {

        this.dialogflowClientService = dialogflowClientService;
        this.dialogflowSuggestionService = dialogflowSuggestionService;
        this.botChatService = botChatService;
    }

    // Mở chatbot
    public ChatWelcomeResponse openChat(
            ChatSessionRequest request,
            UUID userId) {

        try {
            String requestedSessionId = request == null ? null : request.sessionId();

            log.info("[CHAT WELCOME] Bắt đầu mở chat. UserId: {}, SessionId: {}",
                    userId, requestedSessionId);

            log.info("[CHAT WELCOME] Đang gọi Dialogflow WELCOME event");

            DialogflowClientService.DialogflowResult result = dialogflowClientService
                    .detectWelcomeIntent(requestedSessionId);

            log.info("[CHAT WELCOME] Dialogflow trả lời thành công. Intent: {}",
                    result.intentName());

            // Tạo hoặc lấy conversation theo userId và sessionId thực tế
            BotConversation conversation = botChatService.getOrCreateConversation(
                    userId,
                    result.sessionId());

            // Lưu welcome message từ BOT
            botChatService.saveMessage(
                    conversation,
                    BotMessageSender.BOT,
                    result.message(),
                    result.intentName());

            log.info("[CHAT WELCOME] Đang tải câu gợi ý");

            List<String> suggestions = dialogflowSuggestionService.getRandomSuggestions();

            log.info("[CHAT WELCOME] Tải thành công {} câu gợi ý",
                    suggestions.size());

            return new ChatWelcomeResponse(
                    result.message(),
                    result.sessionId(),
                    result.intentName(),
                    suggestions);

        } catch (IllegalArgumentException ex) {
            log.error("[CHAT WELCOME] Dữ liệu không hợp lệ", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin phiên hội thoại không hợp lệ");

        } catch (IllegalStateException ex) {
            log.error("[CHAT WELCOME] Cấu hình câu gợi ý không hợp lệ", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể tải câu gợi ý từ cấu hình Dialogflow");

        } catch (ApiException ex) {
            log.error("[CHAT WELCOME] Lỗi Dialogflow API", ex);

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối đến dịch vụ chatbot");

        } catch (Exception ex) {
            log.error("[CHAT WELCOME] Lỗi không xác định khi mở chat", ex);
            throw ex;
        }
    }

    // Gửi tin nhắn đến chatbot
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

        if (request.sessionId() == null || request.sessionId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Session ID không được để trống");
        }

        try {
            String message = request.message().trim();

            // Tìm conversation hiện tại
            BotConversation conversation = botChatService.getOrCreateConversation(
                    userId,
                    request.sessionId());

            // Lưu câu hỏi của USER trước khi gọi Dialogflow
            botChatService.saveMessage(
                    conversation,
                    BotMessageSender.USER,
                    message,
                    null);

            // Giữ nguyên luồng Dialogflow hiện tại
            DialogflowClientService.DialogflowResult result = dialogflowClientService.detectIntent(
                    message,
                    request.sessionId());

            // Lưu câu trả lời của BOT
            botChatService.saveMessage(
                    conversation,
                    BotMessageSender.BOT,
                    result.message(),
                    result.intentName());

            return new ChatMessageResponse(
                    result.message(),
                    result.sessionId(),
                    result.intentName());

        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin phiên hội thoại không hợp lệ");

        } catch (ApiException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể kết nối đến dịch vụ chatbot");
        }
    }
}
