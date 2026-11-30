package com.comprasco.bakeprofit.metrics.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.metrics.service.ProductSearchEventService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Anota las búsquedas por producto (HU-46, RF66, decisión D1). Es público: el visitante sin sesión
 * también busca. El límite por IP de {@code RateLimitFilter} frena el inflado masivo.
 */
@Tag(name = "Métricas de búsquedas")
@RestController
@RequestMapping("/api/metrics/search-hits")
public class ProductSearchEventController {

    private final ProductSearchEventService searchEventService;

    public ProductSearchEventController(ProductSearchEventService searchEventService) {
        this.searchEventService = searchEventService;
    }

    @Operation(summary = "Anota que un cliente abrió un producto desde los resultados de una búsqueda",
            description = "Solo guarda el producto y la fecha: sin cliente, IP ni texto buscado. "
                    + "Responde 204 también si el producto no existe o está inactivo, para no revelarlo")
    @ApiResponse(responseCode = "204", description = "Solicitud recibida")
    @ApiResponse(responseCode = "429", description = "Demasiadas solicitudes desde la misma IP")
    @PostMapping("/{productId}")
    public ResponseEntity<Void> record(
            @Parameter(description = "Id del producto abierto desde los resultados")
            @PathVariable Long productId) {
        searchEventService.record(productId);
        return ResponseEntity.noContent().build();
    }
}