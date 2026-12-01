package com.comprasco.bakeprofit.catalogadmin.controller;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.service.AdminStoreService;
import com.comprasco.bakeprofit.store.dto.StoreRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Administración de tiendas para el panel (HT-26, RF67). Todo el controlador exige el rol ADMIN
 * (RN-09). Las rutas públicas de {@code /api/stores} no cambian.
 */
@Tag(name = "Catálogo admin · Tiendas")
@RestController
@RequestMapping("/api/admin/catalog/stores")
@PreAuthorize("hasRole('ADMIN')")
public class AdminStoreController {

    private final AdminStoreService storeService;

    public AdminStoreController(AdminStoreService storeService) {
        this.storeService = storeService;
    }

    @Operation(summary = "Consultar una tienda", description = "Devuelve la tienda con el id indicado, activa o inactiva")
    @ApiResponse(responseCode = "200", description = "Tienda encontrada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @GetMapping("/{id}")
    public ResponseEntity<AdminStoreResponse> findById(
            @Parameter(description = "Id de la tienda") @PathVariable Long id) {
        return ResponseEntity.ok(storeService.findById(id));
    }

    @Operation(summary = "Crear una tienda", description = "Registra la tienda dentro de una sección raíz activa")
    @ApiResponse(responseCode = "201", description = "Tienda creada")
    @ApiResponse(responseCode = "400", description = "Validación fallida o categoryId no es una sección raíz")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "categoryId no existe")
    @ApiResponse(responseCode = "409", description = "Ya existe una tienda con ese nombre o la sección está inactiva")
    @PostMapping
    public ResponseEntity<AdminStoreResponse> create(
            @Parameter(description = "Nombre de la tienda e id de su sección raíz")
            @Valid @RequestBody StoreRequest request) {
        AdminStoreResponse response = storeService.create(request.name(), request.categoryId());
        return ResponseEntity
                .created(URI.create("/api/admin/catalog/stores/" + response.id()))
                .body(response);
    }

    @Operation(summary = "Modificar una tienda", description = "Cambia el nombre y la sección raíz de la tienda")
    @ApiResponse(responseCode = "200", description = "Tienda modificada")
    @ApiResponse(responseCode = "400", description = "Validación fallida o categoryId no es una sección raíz")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id o categoryId no existe")
    @ApiResponse(responseCode = "409", description = "Nombre repetido o sección inactiva")
    @PutMapping("/{id}")
    public ResponseEntity<AdminStoreResponse> update(
            @Parameter(description = "Id de la tienda") @PathVariable Long id,
            @Parameter(description = "Nuevo nombre e id de la sección raíz")
            @Valid @RequestBody StoreRequest request) {
        return ResponseEntity.ok(storeService.update(id, request.name(), request.categoryId()));
    }

    @Operation(summary = "Activar una tienda", description = "Cambia el estado de la tienda a activo")
    @ApiResponse(responseCode = "204", description = "Tienda activada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Su sección raíz está inactiva")
    @PatchMapping("/{id}/activate")
    public ResponseEntity<Void> activate(
            @Parameter(description = "Id de la tienda") @PathVariable Long id) {
        storeService.activate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desactivar una tienda", description = "Cambia el estado de la tienda a inactivo")
    @ApiResponse(responseCode = "204", description = "Tienda desactivada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(
            @Parameter(description = "Id de la tienda") @PathVariable Long id) {
        storeService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Eliminar una tienda",
            description = "Borrado físico, solo si nada la referencia: precios, calificaciones, notificaciones, objetivos u ofertas de scraping, o equivalencias de SKU")
    @ApiResponse(responseCode = "204", description = "Tienda eliminada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Tiene relaciones: el mensaje dice cuáles y cuántas, y sugiere desactivarla")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id de la tienda") @PathVariable Long id) {
        storeService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
