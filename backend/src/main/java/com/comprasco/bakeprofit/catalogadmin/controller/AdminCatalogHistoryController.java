package com.comprasco.bakeprofit.catalogadmin.controller;

import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalogadmin.dto.CatalogAuditEntryResponse;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.service.CatalogAuditService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Historial de cambios del catálogo para el panel (HT-26, D5, RN-23). Un solo controlador para las
 * cuatro entidades, para no tocar los controladores de cada una. Todo exige el rol ADMIN (RN-09).
 */
@Tag(name = "Catálogo admin · Historial")
@RestController
@RequestMapping("/api/admin/catalog")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogHistoryController {

    static final String DEFAULT_PAGE_SIZE = "20";

    private final CatalogAuditService auditService;

    public AdminCatalogHistoryController(CatalogAuditService auditService) {
        this.auditService = auditService;
    }

    @Operation(summary = "Historial de una marca",
            description = "De lo más reciente a lo más antiguo, con responsable y fecha. Incluye marcas eliminadas")
    @ApiResponse(responseCode = "200", description = "Página del historial (vacía si no hay cambios registrados)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/brands/{id}/history")
    public ResponseEntity<PagedModel<CatalogAuditEntryResponse>> brandHistory(
            @Parameter(description = "Id de la marca") @PathVariable Long id,
            @Parameter(description = "Página (desde 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + CatalogAuditService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return history(CatalogEntityType.BRAND, id, page, size);
    }

    @Operation(summary = "Historial de una categoría",
            description = "De lo más reciente a lo más antiguo, con responsable y fecha. Incluye categorías eliminadas")
    @ApiResponse(responseCode = "200", description = "Página del historial (vacía si no hay cambios registrados)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/categories/{id}/history")
    public ResponseEntity<PagedModel<CatalogAuditEntryResponse>> categoryHistory(
            @Parameter(description = "Id de la categoría") @PathVariable Long id,
            @Parameter(description = "Página (desde 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + CatalogAuditService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return history(CatalogEntityType.CATEGORY, id, page, size);
    }

    @Operation(summary = "Historial de una tienda",
            description = "De lo más reciente a lo más antiguo, con responsable y fecha. Incluye tiendas eliminadas")
    @ApiResponse(responseCode = "200", description = "Página del historial (vacía si no hay cambios registrados)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/stores/{id}/history")
    public ResponseEntity<PagedModel<CatalogAuditEntryResponse>> storeHistory(
            @Parameter(description = "Id de la tienda") @PathVariable Long id,
            @Parameter(description = "Página (desde 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + CatalogAuditService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return history(CatalogEntityType.STORE, id, page, size);
    }

    @Operation(summary = "Historial de un producto",
            description = "De lo más reciente a lo más antiguo, con responsable y fecha. Incluye productos eliminados")
    @ApiResponse(responseCode = "200", description = "Página del historial (vacía si no hay cambios registrados)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/products/{id}/history")
    public ResponseEntity<PagedModel<CatalogAuditEntryResponse>> productHistory(
            @Parameter(description = "Id del producto") @PathVariable Long id,
            @Parameter(description = "Página (desde 0)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + CatalogAuditService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return history(CatalogEntityType.PRODUCT, id, page, size);
    }

    private ResponseEntity<PagedModel<CatalogAuditEntryResponse>> history(CatalogEntityType type, Long id,
            int page, int size) {
        return ResponseEntity.ok(auditService.history(type, id, page, size));
    }
}