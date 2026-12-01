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

    public AiRequestMessages(@Value("${app.ai-quota.free-message-max-chars}") int freeMessageMaxChars) {
        this.freeMessageMaxChars = freeMessageMaxChars;
    }

    public List<AiMessage> forPlan(AiChatRequest request, Plan plan) {
        List<AiMessage> messages = new ArrayList<>();

        if (request.history() != null) {
            for (AiChatRequest.Turn turn : request.history()) {
                // El DTO ya garantiza role ∈ {user, assistant}
                String geminiRole = "assistant".equals(turn.role()) ? "model" : "user";
                messages.add(AiMessage.of(geminiRole, turn.content()));
            }
        }

        messages.add(AiMessage.of("user", request.message()));
        if (plan == Plan.FREE) {
            StringBuilder text = new StringBuilder();
            messages.forEach(message -> message.parts().forEach(text::append));
            String complete = text.toString().strip();
            int length = complete.codePointCount(0, complete.length());
            if (length > freeMessageMaxChars) {
                throw new AiMessageTooLongException(length, freeMessageMaxChars);
            }
        }
        return messages;
    }
}
