
package com.project.chat.mapper;

import com.project.chat.dto.response.BotConversationResponse;
import com.project.chat.model.BotConversation;
import org.springframework.stereotype.Component;

@Component
public class BotConversationMapper {

    public BotConversationResponse toResponse(BotConversation conversation) {

        if (conversation == null) {
            return null;
        }

        return new BotConversationResponse(
                conversation.getId(),
                conversation.getSessionId(),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt());
    }
}
