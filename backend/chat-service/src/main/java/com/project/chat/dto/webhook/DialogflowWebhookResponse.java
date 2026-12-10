
package com.project.chat.dto.webhook;

import java.util.Map;

public record DialogflowWebhookResponse(
                String fulfillmentText,
                Map<String, Object> payload) {
}
