
package com.project.chat.controller;

import com.project.chat.dto.response.BotChatHistoryResponse;
import com.project.chat.dto.response.BotConversationResponse;
import com.project.chat.security.JwtUserUtil;
import com.project.chat.service.chat.BotChatService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat/bot")
public class BotChatController {

    private final BotChatService botChatService;

    public BotChatController(BotChatService botChatService) {
        this.botChatService = botChatService;
    }

    // Lấy danh sách conversation của user hiện tại
    @GetMapping("/conversations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<BotConversationResponse>> getUserConversations(
            Principal principal) {

        UUID userId = JwtUserUtil.extractUserId(principal);

        return ResponseEntity.ok(
                botChatService.getUserConversations(userId));
    }

    // Lấy lịch sử tin nhắn của một conversation
    @GetMapping("/conversations/{conversationId}/messages")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BotChatHistoryResponse> getChatHistory(
            Principal principal,
            @PathVariable UUID conversationId) {

        UUID userId = JwtUserUtil.extractUserId(principal);

        return ResponseEntity.ok(
                botChatService.getChatHistory(userId, conversationId));
    }
}
