
package com.project.chat.mapper;

import com.project.chat.dto.response.BotMessageResponse;
import com.project.chat.model.BotMessage;
import org.springframework.stereotype.Component;

@Component
public class BotMessageMapper {

    public BotMessageResponse toResponse(BotMessage message) {

        if (message == null) {
            return null;
        }

        return new BotMessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSenderType().name(),
                message.getContent(),
                message.getIntentName(),
                message.getCreatedAt());
    }
}
