package com.comprasco.bakeprofit.core.response;

import java.time.LocalDateTime;
import com.comprasco.bakeprofit.ai.exception.AiQuotaType;
import org.springframework.http.HttpStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Body estándar para todos los errores HTTP que devuelve la API.
 */

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ErrorResponse {
    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String message;
    private String path;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String code;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AiQuotaType quotaType;

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return ErrorResponse.builder().timestamp(LocalDateTime.now()).status(status.value())
                .error(status.getReasonPhrase()).message(message).path(path).build();
    }
}
