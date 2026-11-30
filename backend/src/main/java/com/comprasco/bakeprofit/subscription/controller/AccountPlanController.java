package com.comprasco.bakeprofit.subscription.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.security.CurrentUser;
import com.comprasco.bakeprofit.core.response.ErrorResponse;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse;
import com.comprasco.bakeprofit.subscription.service.AccountPlanService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/account")
public class AccountPlanController {

    @GetMapping("/plan/free-limits")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountPlanService.FreePlanLimits> getFreePlanLimits() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountPlans.getFreePlanLimits());
    }

    private final AccountPlanService accountPlans;

    public AccountPlanController(AccountPlanService accountPlans) {
        this.accountPlans = accountPlans;
    }

    @Operation(summary = "Consultar mi plan y consumo",
        description = "Requiere el rol USER. Devuelve las cuotas de IA y recetas, los seguimientos activos y el tope por mensaje.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Plan y consumo de la cuenta autenticada",
        headers = @Header(name = "Cache-Control", description = "no-store"),
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = AccountPlanResponse.class)))
    @ApiResponse(responseCode = "401", description = "JWT ausente o inválido, o cuenta inactiva",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "403", description = "Rol no permitido",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "La cuenta desapareció después de autenticar la solicitud",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED al exceder la frecuencia de solicitudes por IP",
        headers = @Header(name = "Retry-After", description = "Segundos hasta que se restablezca el límite"),
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/plan")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountPlanResponse> getPlan(@Parameter(hidden = true) @CurrentUser User user) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(accountPlans.getAccountPlan(user.getId()));
    }
}
