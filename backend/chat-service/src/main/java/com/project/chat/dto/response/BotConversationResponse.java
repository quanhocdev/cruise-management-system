
package com.project.chat.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BotConversationResponse(
        UUID id,
        String sessionId,
        Instant createdAt,
        Instant updatedAt) {
}
