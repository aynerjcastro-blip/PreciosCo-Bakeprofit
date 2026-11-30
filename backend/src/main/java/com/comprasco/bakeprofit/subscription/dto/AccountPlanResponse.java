package com.comprasco.bakeprofit.subscription.dto;

import java.time.OffsetDateTime;

import com.comprasco.bakeprofit.auth.entity.Plan;
import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record AccountPlanResponse(
        Plan plan,
        MonthlyUsage aiQueries,
        MonthlyUsage recipeQueries,
        FollowUsage follows,
        @Schema(nullable = true,
            description = "Puntos de código Unicode por mensaje completo. Null indica que el plan no añade un tope.")
        Integer maxMessageChars) {

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record MonthlyUsage(
            int used,
            @Schema(nullable = true, description = "Cupo mensual. Null indica sin tope.")
            Integer limit,
            @Schema(nullable = true, description = "Fecha de reinicio por cuenta, si está registrada.")
            OffsetDateTime resetAt) {
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record FollowUsage(
            long used,
            @Schema(nullable = true, description = "Tope de seguimientos simultáneos. Null indica sin tope.")
            Integer limit) {
    }
}
