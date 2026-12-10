
package com.project.chat.dto.response;

import java.util.List;

public record BotChatHistoryResponse(
        BotConversationResponse conversation,
        List<BotMessageResponse> messages) {
}
