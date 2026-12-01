package com.comprasco.bakeprofit.ai.parts;

import java.util.List;

/**
 * Lo que el usuario busca, extraído de su mensaje.
 *
 * @param partsRequest false si el mensaje no es sobre repuestos de automóvil
 * @param part         la pieza en palabras simples ("pastillas de freno"); vacío si no se entiende
 * @param searchTerms  términos para buscar la pieza en el nombre del producto, del más específico al
 *                     más general
 * @param make         marca del vehículo ("Chevrolet"); vacío si no la dijo
 * @param model        modelo del vehículo ("Spark GT"); vacío si no lo dijo
 * @param year         año del vehículo; 0 si no lo dijo
 * @param reference    referencia del fabricante u OEM que escribió el usuario; vacío si no hay
 */
public record PartRequest(boolean partsRequest, String part, List<String> searchTerms, String make,
        String model, int year, String reference) {

    public boolean hasPart() {
        return !part.isBlank() && !searchTerms.isEmpty();
    }

    public boolean hasReference() {
        return !reference.isBlank();
    }

    public boolean hasVehicle() {
        return !make.isBlank() || !model.isBlank();
    }

    /** "Chevrolet Spark GT 2015", o vacío. */
    public String vehicle() {
        String text = (make + " " + model).strip();
        return year > 0 ? (text + " " + year).strip() : text;
    }
}
