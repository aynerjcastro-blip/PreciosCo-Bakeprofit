package com.comprasco.bakeprofit.metrics.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.metrics.dto.ProductRankingsResponse;
import com.comprasco.bakeprofit.metrics.service.ProductRankingsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Rankings de productos más seguidos y más buscados para el administrador (HU-46, RF66).
 * Todo el controlador exige el rol ADMIN.
 */
@Tag(name = "Métricas de administración")
@RestController
@RequestMapping("/api/admin/metrics")
@PreAuthorize("hasRole('ADMIN')")
public class ProductRankingsController {

    private final ProductRankingsService rankingsService;

    public ProductRankingsController(ProductRankingsService rankingsService) {
        this.rankingsService = rankingsService;
    }

    @Operation(summary = "Rankings de productos",
            description = "Más seguidos: cuenta todo seguimiento de un cliente activo, aunque tenga el aviso "
                    + "pausado o bloqueado por el plan; excluye cuentas desactivadas o eliminadas y productos "
                    + "inactivos. Orden de mayor a menor; empates por nombre")
    @ApiResponse(responseCode = "200", description = "Rankings calculados")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/rankings")
    public ResponseEntity<ProductRankingsResponse> rankings() {
        return ResponseEntity.ok(rankingsService.rankings());
    }
}