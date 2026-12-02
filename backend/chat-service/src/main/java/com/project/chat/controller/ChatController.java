
package com.project.chat.controller;

import com.project.chat.dto.chat.ChatMessageRequest;
import com.project.chat.dto.chat.ChatMessageResponse;
import com.project.chat.dto.chat.ChatSessionRequest;
import com.project.chat.dto.chat.ChatWelcomeResponse;
import com.project.chat.security.JwtUserUtil;
import com.project.chat.service.chat.ChatService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/welcome")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ChatWelcomeResponse> openChat(
            Principal principal,
            @RequestBody(required = false) ChatSessionRequest request) {

        UUID userId = JwtUserUtil.extractUserId(principal);

        return ResponseEntity.ok(
                chatService.openChat(request, userId));
    }

    @PostMapping("/message")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ChatMessageResponse> sendMessage(
            Principal principal,
            @Valid @RequestBody ChatMessageRequest request) {

        UUID userId = JwtUserUtil.extractUserId(principal);

        return ResponseEntity.ok(
                chatService.sendMessage(request, userId));
    }
}
