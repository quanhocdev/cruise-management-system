
package com.project.chat.service.chat;

import com.project.chat.dto.response.BotChatHistoryResponse;
import com.project.chat.dto.response.BotConversationResponse;
import com.project.chat.dto.response.BotMessageResponse;
import com.project.chat.mapper.BotConversationMapper;
import com.project.chat.mapper.BotMessageMapper;
import com.project.chat.model.BotConversation;
import com.project.chat.model.BotMessage;
import com.project.chat.model.enums.BotMessageSender;
import com.project.chat.repository.BotConversationRepository;
import com.project.chat.repository.BotMessageRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class BotChatService {

    private final BotConversationRepository botConversationRepository;
    private final BotMessageRepository botMessageRepository;
    private final BotConversationMapper botConversationMapper;
    private final BotMessageMapper botMessageMapper;

    public BotChatService(
            BotConversationRepository botConversationRepository,
            BotMessageRepository botMessageRepository,
            BotConversationMapper botConversationMapper,
            BotMessageMapper botMessageMapper) {

        this.botConversationRepository = botConversationRepository;
        this.botMessageRepository = botMessageRepository;
        this.botConversationMapper = botConversationMapper;
        this.botMessageMapper = botMessageMapper;
    }

    // Tìm conversation hoặc tạo mới
    @Transactional
    public BotConversation getOrCreateConversation(
            UUID userId,
            String sessionId) {

        if (userId == null || sessionId == null || sessionId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin cuộc hội thoại không hợp lệ");
        }

        return botConversationRepository
                .findByUserIdAndSessionId(userId, sessionId)
                .orElseGet(() -> {
                    BotConversation conversation = new BotConversation();

                    conversation.setUserId(userId);
                    conversation.setSessionId(sessionId);

                    return botConversationRepository.save(conversation);
                });
    }

    // Lưu tin nhắn của USER hoặc BOT
    @Transactional
    public BotMessage saveMessage(
            BotConversation conversation,
            BotMessageSender senderType,
            String content,
            String intentName) {

        if (conversation == null || senderType == null
                || content == null || content.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thông tin tin nhắn không hợp lệ");
        }

        BotMessage message = new BotMessage();

        message.setConversation(conversation);
        message.setSenderType(senderType);
        message.setContent(content);
        message.setIntentName(intentName);

        return botMessageRepository.save(message);
    }

    // Lấy lịch sử hội thoại
    @Transactional(readOnly = true)
    public BotChatHistoryResponse getChatHistory(
            UUID userId,
            UUID conversationId) {

        BotConversation conversation = botConversationRepository
                .findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy cuộc hội thoại"));

        // Đảm bảo user chỉ xem được lịch sử của chính mình
        if (!conversation.getUserId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn không có quyền truy cập cuộc hội thoại này");
        }

        BotConversationResponse conversationResponse = botConversationMapper.toResponse(conversation);

        List<BotMessageResponse> messages = botMessageRepository
                .findByConversation_IdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(botMessageMapper::toResponse)
                .toList();

        return new BotChatHistoryResponse(
                conversationResponse,
                messages);
    }

    // Lấy danh sách cuộc hội thoại của user
    @Transactional(readOnly = true)
    public List<BotConversationResponse> getUserConversations(UUID userId) {

        return botConversationRepository
                .findAllByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .map(botConversationMapper::toResponse)
                .toList();
    }
}
