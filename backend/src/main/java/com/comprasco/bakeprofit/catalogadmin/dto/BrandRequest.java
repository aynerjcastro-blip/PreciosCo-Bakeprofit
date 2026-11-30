package com.comprasco.bakeprofit.catalogadmin.dto;

import com.comprasco.bakeprofit.catalog.entity.Brand;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos para crear o renombrar una marca desde el panel (HT-26, RF43). */
public record BrandRequest(
        @Schema(description = "Nombre de la marca; único sin distinguir tildes ni mayúsculas", example = "Alquería")
        @NotBlank(message = "El nombre de la marca es obligatorio")
        @Size(max = Brand.NAME_MAX_LENGTH, message = "El nombre de la marca no puede superar 100 caracteres")
        String name) {
}
