package com.comprasco.bakeprofit.catalog.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalog.dto.BrandResponse;
import com.comprasco.bakeprofit.catalog.service.BrandService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Marcas")
@RestController
@RequestMapping("/api/brands")
public class BrandController {
    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    @Operation(summary = "Marcas disponibles en la búsqueda",
            description = "Lista pública por sección activa y categoría hoja opcional, independiente de las tiendas seleccionadas.")
    @ApiResponse(responseCode = "200", description = "Marcas únicas ordenadas por nombre")
    @ApiResponse(responseCode = "400", description = "Sección omitida o identificador no numérico")
    @ApiResponse(responseCode = "404", description = "Sección no válida o categoría ajena a la sección")
    @GetMapping
    public ResponseEntity<List<BrandResponse>> findBrands(
            @Parameter(description = "ID de una sección activa") @RequestParam Long sectionId,
            @Parameter(description = "ID de una categoría hoja de la sección")
            @RequestParam(required = false) Long categoryId) {
        return ResponseEntity.ok(brandService.findInSearchScope(sectionId, categoryId));
    }
}
