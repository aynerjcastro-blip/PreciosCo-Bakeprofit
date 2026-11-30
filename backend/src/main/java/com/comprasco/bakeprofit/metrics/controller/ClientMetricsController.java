package com.comprasco.bakeprofit.metrics.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.metrics.ActivityPeriod;
import com.comprasco.bakeprofit.metrics.dto.ClientMetricsResponse;
import com.comprasco.bakeprofit.metrics.service.ClientMetricsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Métricas de clientes activos para el administrador (HU-45, RF65).
 * Todo el controlador exige el rol ADMIN.
 */
@Tag(name = "Métricas de administración")
@RestController
@RequestMapping("/api/admin/metrics")
@PreAuthorize("hasRole('ADMIN')")
public class ClientMetricsController {

    private final ClientMetricsService metricsService;

    public ClientMetricsController(ClientMetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @Operation(summary = "Clientes activos y promedios por periodo",
            description = "Cliente activo = cuenta USER, activa y no eliminada, con al menos una petición "
                    + "autenticada. DAY: últimos 30 días; WEEK: últimas 12 semanas; MONTH: últimos 12 meses. "
                    + "Incluye los clientes en línea ahora (actividad en los últimos 5 minutos)")
    @ApiResponse(responseCode = "200", description = "Métricas del periodo")
    @ApiResponse(responseCode = "400", description = "Periodo inválido")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/clients")
    public ResponseEntity<ClientMetricsResponse> clients(
            @Parameter(description = "DAY, WEEK o MONTH")
            @RequestParam(defaultValue = "DAY") ActivityPeriod period) {
        return ResponseEntity.ok(metricsService.clientMetrics(period));
    }
}