package com.comprasco.bakeprofit.catalogadmin.controller;

import java.net.URI;

import org.springframework.data.web.PagedModel;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.BrandRequest;
import com.comprasco.bakeprofit.catalogadmin.service.AdminBrandService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Administración de marcas para el panel (HT-26, RF43). Todo el controlador exige el rol ADMIN
 * (RN-09). Las marcas no tenían ningún endpoint: este es el único.
 */
@Tag(name = "Catálogo admin · Marcas")
@RestController
@RequestMapping("/api/admin/catalog/brands")
@PreAuthorize("hasRole('ADMIN')")
public class AdminBrandController {

    static final String DEFAULT_PAGE_SIZE = "20";

    private final AdminBrandService brandService;

    public AdminBrandController(AdminBrandService brandService) {
        this.brandService = brandService;
    }

    @Operation(summary = "Listar y filtrar marcas",
            description = "De la más reciente a la más antigua, activas e inactivas, con el número de productos "
                    + "de cada una. Todos los filtros son opcionales y se combinan")
    @ApiResponse(responseCode = "200", description = "Página de marcas")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping
    public ResponseEntity<PagedModel<AdminBrandResponse>> search(
            @Parameter(description = "Texto del nombre; sin tildes ni mayúsculas")
            @RequestParam(required = false) String q,
            @Parameter(description = "true solo activas, false solo inactivas; sin enviar, todas")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminBrandService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        AdminBrandSearchCriteria criteria = AdminBrandSearchCriteria.of(q, active);
        return ResponseEntity.ok(brandService.search(criteria, page, size));
    }

    @Operation(summary = "Consultar una marca", description = "Devuelve la marca con el id indicado, activa o inactiva")
    @ApiResponse(responseCode = "200", description = "Marca encontrada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @GetMapping("/{id}")
    public ResponseEntity<AdminBrandResponse> findById(
            @Parameter(description = "Id de la marca") @PathVariable Long id) {
        return ResponseEntity.ok(brandService.findById(id));
    }

    @Operation(summary = "Crear una marca", description = "Registra una marca nueva, activa")
    @ApiResponse(responseCode = "201", description = "Marca creada")
    @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 100 caracteres")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "409", description = "Ya existe una marca con ese nombre, sin distinguir tildes ni mayúsculas")
    @PostMapping
    public ResponseEntity<AdminBrandResponse> create(
            @Parameter(description = "Nombre de la marca") @Valid @RequestBody BrandRequest request) {
        AdminBrandResponse response = brandService.create(request.name());
        return ResponseEntity
                .created(URI.create("/api/admin/catalog/brands/" + response.id()))
                .body(response);
    }

    @Operation(summary = "Renombrar una marca",
            description = "Cambia el nombre de la marca. Sus productos la siguen usando con el nombre nuevo")
    @ApiResponse(responseCode = "200", description = "Marca renombrada")
    @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 100 caracteres")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Otra marca ya tiene ese nombre")
    @PutMapping("/{id}")
    public ResponseEntity<AdminBrandResponse> rename(
            @Parameter(description = "Id de la marca") @PathVariable Long id,
            @Parameter(description = "Nombre nuevo") @Valid @RequestBody BrandRequest request) {
        return ResponseEntity.ok(brandService.rename(id, request.name()));
    }

    @Operation(summary = "Activar una marca", description = "Vuelve a permitir asignarla a productos desde el panel")
    @ApiResponse(responseCode = "204", description = "Marca activada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @PatchMapping("/{id}/activate")
    public ResponseEntity<Void> activate(
            @Parameter(description = "Id de la marca") @PathVariable Long id) {
        brandService.activate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desactivar una marca",
            description = "No oculta sus productos: solo impide asignarla a productos nuevos o editados desde el panel")
    @ApiResponse(responseCode = "204", description = "Marca desactivada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(
            @Parameter(description = "Id de la marca") @PathVariable Long id) {
        brandService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Eliminar una marca", description = "Borrado físico, solo si ningún producto la usa")
    @ApiResponse(responseCode = "204", description = "Marca eliminada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Tiene productos: el mensaje dice cuántos y sugiere desactivarla")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id de la marca") @PathVariable Long id) {
        brandService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
