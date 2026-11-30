package com.comprasco.bakeprofit.ai.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.comprasco.bakeprofit.ai.dto.AiChatRequest;
import com.comprasco.bakeprofit.ai.dto.AiMessage;
import com.comprasco.bakeprofit.ai.exception.AiMessageTooLongException;
import com.comprasco.bakeprofit.auth.entity.Plan;

@Component
public class AiRequestMessages {
    private final int freeMessageMaxChars;
    private final int maxHistoryMessages;

    public AiRequestMessages(@Value("${app.ai-quota.free-message-max-chars}") int freeMessageMaxChars,
            @Value("${app.ai-chat.max-history-messages}") int maxHistoryMessages) {
        this.freeMessageMaxChars = freeMessageMaxChars;
        this.maxHistoryMessages = Math.max(0, maxHistoryMessages);
    }

    public List<AiMessage> forPlan(AiChatRequest request, Plan plan) {
        String message = request.message().replaceAll("(?U)^\\s+|\\s+$", "");
        if (plan != Plan.PREMIUM) {
            int length = message.codePointCount(0, message.length());
            if (length > freeMessageMaxChars) {
                throw new AiMessageTooLongException(length, freeMessageMaxChars);
            }
        }
        List<AiMessage> messages = new ArrayList<>();

        if (request.history() != null) {
            List<AiChatRequest.Turn> history = request.history();
            for (AiChatRequest.Turn turn : history.subList(Math.max(0, history.size() - maxHistoryMessages), history.size())) {
                // El DTO ya garantiza role ∈ {user, assistant}
                String geminiRole = "assistant".equals(turn.role()) ? "model" : "user";
                messages.add(AiMessage.of(geminiRole, turn.content()));
            }
        }

        messages.add(AiMessage.of("user", message));
        return messages;
    }
}
