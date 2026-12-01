package com.comprasco.bakeprofit.price.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.price.dto.PriceHistoryResponse;
import com.comprasco.bakeprofit.price.service.PriceHistoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Historial de precios para el administrador (HT-27, RF44, RF68). Todo el controlador exige el rol
 * ADMIN.
 */
@Tag(name = "Historial de precios (administración)")
@RestController
@RequestMapping("/api/admin/prices")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPriceHistoryController {

    private final PriceHistoryService historyService;

    public AdminPriceHistoryController(PriceHistoryService historyService) {
        this.historyService = historyService;
    }

    @Operation(summary = "Historial de precios de un producto por tienda",
            description = "Periodos de precio (valor, vigente desde, visto por última vez, fuente) agrupados por "
                    + "tienda y en orden cronológico. Sin precios en el rango, la lista de tiendas viene vacía.")
    @ApiResponse(responseCode = "200", description = "Historial")
    @ApiResponse(responseCode = "400", description = "Rango fuera de 1 a 3650 días")
    @ApiResponse(responseCode = "404", description = "El producto no existe")
    @GetMapping("/products/{productId}/history")
    public ResponseEntity<PriceHistoryResponse> history(
            @Parameter(description = "Id del producto") @PathVariable Long productId,
            @Parameter(description = "Últimos N días, incluido hoy; sin valor = todo el historial")
            @RequestParam(required = false) Integer days) {
        return ResponseEntity.ok(historyService.history(productId, days));
    }
}
