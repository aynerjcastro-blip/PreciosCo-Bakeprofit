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

import com.comprasco.bakeprofit.catalog.dto.CategoryRequest;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.service.AdminCategoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Administración de categorías para el panel (HT-26, RF43). Todo el controlador exige el rol ADMIN
 * (RN-09). Las rutas públicas de {@code /api/categories} no cambian.
 */
@Tag(name = "Catálogo admin · Categorías")
@RestController
@RequestMapping("/api/admin/catalog/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCategoryController {

    private final AdminCategoryService categoryService;

    public AdminCategoryController(AdminCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "Consultar una categoría", description = "Devuelve la categoría con el id indicado, activa o inactiva")
    @ApiResponse(responseCode = "200", description = "Categoría encontrada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @GetMapping("/{id}")
    public ResponseEntity<AdminCategoryResponse> findById(
            @Parameter(description = "Id de la categoría") @PathVariable Long id) {
        return ResponseEntity.ok(categoryService.findById(id));
    }

    @Operation(summary = "Crear una categoría",
            description = "Sin parentId crea una sección raíz; con parentId crea una categoría hoja bajo esa sección")
    @ApiResponse(responseCode = "201", description = "Categoría creada")
    @ApiResponse(responseCode = "400", description = "Validación fallida o el padre no es una sección raíz")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "parentId no existe")
    @ApiResponse(responseCode = "409", description = "Ya existe una categoría con ese nombre o la sección raíz está inactiva")
    @PostMapping
    public ResponseEntity<AdminCategoryResponse> create(
            @Parameter(description = "Nombre y, para una categoría hoja, id de su sección raíz")
            @Valid @RequestBody CategoryRequest request) {
        AdminCategoryResponse response = categoryService.create(request.name(), request.parentId());
        return ResponseEntity
                .created(URI.create("/api/admin/catalog/categories/" + response.id()))
                .body(response);
    }

    @Operation(summary = "Modificar una categoría",
            description = "Cambia el nombre. Si se envía parentId, también la sección raíz; si no, se conserva")
    @ApiResponse(responseCode = "200", description = "Categoría modificada")
    @ApiResponse(responseCode = "400", description = "Validación fallida o jerarquía inválida")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id o parentId no existe")
    @ApiResponse(responseCode = "409", description = "Nombre repetido o sección raíz inactiva")
    @PutMapping("/{id}")
    public ResponseEntity<AdminCategoryResponse> update(
            @Parameter(description = "Id de la categoría") @PathVariable Long id,
            @Parameter(description = "Nuevo nombre y, opcionalmente, nueva sección raíz")
            @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(categoryService.update(id, request.name(), request.parentId()));
    }

    @Operation(summary = "Activar una categoría",
            description = "Si es una sección raíz, activa en cascada sus categorías hijas, tiendas y productos")
    @ApiResponse(responseCode = "204", description = "Categoría activada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Su sección raíz está inactiva")
    @PatchMapping("/{id}/activate")
    public ResponseEntity<Void> activate(
            @Parameter(description = "Id de la categoría") @PathVariable Long id) {
        categoryService.activate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desactivar una categoría",
            description = "Si es una sección raíz, desactiva en cascada sus categorías hijas, tiendas y productos")
    @ApiResponse(responseCode = "204", description = "Categoría desactivada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(
            @Parameter(description = "Id de la categoría") @PathVariable Long id) {
        categoryService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Eliminar una categoría",
            description = "Borrado físico, solo si nada la referencia: categorías hijas, productos, tiendas u objetivos de scraping")
    @ApiResponse(responseCode = "204", description = "Categoría eliminada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Tiene relaciones: el mensaje dice cuáles y cuántas, y sugiere desactivarla")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id de la categoría") @PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
