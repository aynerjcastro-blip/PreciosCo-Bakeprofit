package com.comprasco.bakeprofit.catalog.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.dto.BrandResponse;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;

/**
 * Resuelve marcas por nombre y lista las disponibles como filtro de búsqueda.
 */
@Service
@Transactional(readOnly = true)
public class BrandService {

    private static final String BRAND_NOT_FOUND_AFTER_INSERT_MESSAGE =
            "La marca '%s' no se encontró después de registrarla.";

    private final BrandRepository brandRepository;
    private final CategoryService categoryService;

    public BrandService(BrandRepository brandRepository, CategoryService categoryService) {
        this.brandRepository = brandRepository;
        this.categoryService = categoryService;
    }

    public List<BrandResponse> findInSearchScope(Long sectionId, Long categoryId) {
        categoryService.requireSearchScope(sectionId, categoryId);
        return brandRepository.findInSearchScope(sectionId, categoryId).stream()
                .map(BrandResponse::from)
                .toList();
    }

    /**
     * Devuelve la marca con ese nombre sin distinguir tildes ni mayúsculas, o la registra si no existe.
     *
     * <p>
     * Inserta si falta y después busca, en lugar de buscar, crear y capturar el error:
     * dos peticiones que crean la misma marca a la vez obtienen la misma fila sin que
     * ninguna transacción quede abortada. "diana" reutiliza "Diana" y "ALQUERIA" reutiliza
     * "Alquería": la marca conserva el nombre con el que se registró primero.
     * </p>
     */
    @Transactional
    public Brand resolveByName(String name) {
        String trimmedName = name.trim();
        brandRepository.insertIfAbsent(trimmedName);
        return brandRepository.findByNameMatchingIndex(trimmedName)
                .orElseThrow(() -> new IllegalStateException(
                        BRAND_NOT_FOUND_AFTER_INSERT_MESSAGE.formatted(trimmedName)));
    }
}
