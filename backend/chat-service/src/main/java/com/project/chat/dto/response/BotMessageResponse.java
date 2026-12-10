
package com.project.chat.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BotMessageResponse(
        UUID id,
        UUID conversationId,
        String senderType,
        String content,
        String intentName,
        Instant createdAt) {
}
