package com.comprasco.bakeprofit.catalogadmin.controller;

import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategorySearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.CategoryLevel;
import com.comprasco.bakeprofit.catalogadmin.service.AdminCatalogSearchService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Listados del panel de categorías, tiendas y productos (HT-26, D7). Un solo controlador para las tres
 * entidades, para no tocar los controladores de cada una; el de marcas ya trae su propio listado. Todo
 * exige el rol ADMIN (RN-09). Las rutas públicas de {@code /api/categories}, {@code /api/stores} y
 * {@code /api/products} no cambian.
 */
@Tag(name = "Catálogo admin · Listados")
@RestController
@RequestMapping("/api/admin/catalog")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogSearchController {

    static final String DEFAULT_PAGE_SIZE = "20";

    private final AdminCatalogSearchService searchService;

    public AdminCatalogSearchController(AdminCatalogSearchService searchService) {
        this.searchService = searchService;
    }

    @Operation(summary = "Listar y filtrar categorías",
            description = "De la más reciente a la más antigua, activas e inactivas, con los conteos de relaciones "
                    + "de cada fila. Todos los filtros son opcionales y se combinan")
    @ApiResponse(responseCode = "200", description = "Página de categorías")
    @ApiResponse(responseCode = "400", description = "Nivel distinto de ROOT o LEAF")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/categories")
    public ResponseEntity<PagedModel<AdminCategoryResponse>> categories(
            @Parameter(description = "Texto del nombre; sin tildes ni mayúsculas")
            @RequestParam(required = false) String q,
            @Parameter(description = "true solo activas, false solo inactivas; sin enviar, todas")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "ROOT solo secciones raíz, LEAF solo categorías hoja; sin enviar, ambos")
            @RequestParam(required = false) CategoryLevel level,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminCatalogSearchService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return ResponseEntity.ok(
                searchService.categories(AdminCategorySearchCriteria.of(q, active, level), page, size));
    }

    @Operation(summary = "Listar y filtrar tiendas",
            description = "De la más reciente a la más antigua, activas e inactivas, con los conteos de relaciones "
                    + "de cada fila. Todos los filtros son opcionales y se combinan")
    @ApiResponse(responseCode = "200", description = "Página de tiendas")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/stores")
    public ResponseEntity<PagedModel<AdminStoreResponse>> stores(
            @Parameter(description = "Texto del nombre; sin tildes ni mayúsculas")
            @RequestParam(required = false) String q,
            @Parameter(description = "true solo activas, false solo inactivas; sin enviar, todas")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Id de la sección raíz de la tienda")
            @RequestParam(required = false) Long sectionId,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminCatalogSearchService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return ResponseEntity.ok(
                searchService.stores(AdminStoreSearchCriteria.of(q, active, sectionId), page, size));
    }

    @Operation(summary = "Listar y filtrar productos",
            description = "Del más reciente al más antiguo, activos e inactivos, con los conteos de relaciones "
                    + "de cada fila. Todos los filtros son opcionales y se combinan")
    @ApiResponse(responseCode = "200", description = "Página de productos")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/products")
    public ResponseEntity<PagedModel<AdminProductResponse>> products(
            @Parameter(description = "Texto del nombre; sin tildes ni mayúsculas")
            @RequestParam(required = false) String q,
            @Parameter(description = "true solo activos, false solo inactivos; sin enviar, todos")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Id de una categoría hoja, o de una sección raíz para incluir todas sus hojas")
            @RequestParam(required = false) Long categoryId,
            @Parameter(description = "Id de la marca")
            @RequestParam(required = false) Long brandId,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminCatalogSearchService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return ResponseEntity.ok(
                searchService.products(AdminProductSearchCriteria.of(q, active, categoryId, brandId), page, size));
    }
}