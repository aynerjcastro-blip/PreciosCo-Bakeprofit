package com.comprasco.bakeprofit.catalog.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.exception.BrandAlreadyExistsException;
import com.comprasco.bakeprofit.catalog.exception.BrandInUseException;
import com.comprasco.bakeprofit.catalog.exception.BrandInactiveException;
import com.comprasco.bakeprofit.catalog.exception.BrandNotFoundException;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;

/**
 * Único creador y modificador de marcas. {@link #resolveByName(String)} las registra sin ruido al
 * crear productos; el resto de métodos los usa la administración del panel (HT-26, RF43), que es
 * quien expone los endpoints.
 */
@Service
@Transactional(readOnly = true)
public class BrandService {

    private static final String BRAND_NOT_FOUND_AFTER_INSERT_MESSAGE =
            "La marca '%s' no se encontró después de registrarla.";

    private final BrandRepository brandRepository;

    public BrandService(BrandRepository brandRepository) {
        this.brandRepository = brandRepository;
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

    public Brand findById(Long id) {
        return brandRepository.findById(id).orElseThrow(() -> new BrandNotFoundException(id));
    }

    /**
     * Crea una marca nueva. A diferencia de {@link #resolveByName(String)}, un nombre repetido es un
     * error (409): el administrador debe saber que esa marca ya existe. {@code insertIfAbsent} devuelve
     * 0 cuando ya había una, también si otra petición la insertó a la vez.
     */
    @Transactional
    public Brand create(String name) {
        String trimmedName = name.trim();
        if (brandRepository.insertIfAbsent(trimmedName) == 0) {
            throw new BrandAlreadyExistsException(trimmedName);
        }
        return brandRepository.findByNameMatchingIndex(trimmedName)
                .orElseThrow(() -> new IllegalStateException(
                        BRAND_NOT_FOUND_AFTER_INSERT_MESSAGE.formatted(trimmedName)));
    }

    /**
     * Cambia el nombre de la marca. Cambiar solo las mayúsculas o las tildes de su propio nombre
     * ("Diana" a "DIANA") es válido: el conflicto es con OTRA marca. El índice único es la segunda
     * barrera si otra petición se adelanta entre la consulta y el guardado.
     */
    @Transactional
    public Brand rename(Long id, String newName) {
        Brand brand = findById(id);
        String trimmedName = newName.trim();
        if (brandRepository.existsOtherWithName(trimmedName, id)) {
            throw new BrandAlreadyExistsException(trimmedName);
        }
        brand.rename(trimmedName);
        try {
            return brandRepository.saveAndFlush(brand);
        } catch (DataIntegrityViolationException e) {
            throw new BrandAlreadyExistsException(trimmedName);
        }
    }

    @Transactional
    public void activate(Long id) {
        findById(id).activate();
    }

    @Transactional
    public void deactivate(Long id) {
        findById(id).deactivate();
    }

    /**
     * Borra la marca. Quien la llama revisa antes que no tenga productos (D4) para poder decir
     * cuántos son; la llave foránea {@code fk_products_brands} es la segunda barrera.
     */
    @Transactional
    public void delete(Long id) {
        Brand brand = findById(id);
        try {
            brandRepository.delete(brand);
            brandRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BrandInUseException(brand.getName());
        }
    }

    /**
     * Rechaza (409) una marca desactivada que se quiere asignar a un producto desde el panel (D3).
     * Una marca que no existe todavía pasa: se registra al guardar el producto. Si el producto ya
     * tenía esa marca, se puede seguir editando aunque esté desactivada: no se le está asignando.
     *
     * @param name           nombre de la marca que trae la petición
     * @param currentBrandId id de la marca que el producto ya tiene, o null si crea o no tenía
     */
    public void ensureAssignable(String name, Long currentBrandId) {
        brandRepository.findByNameMatchingIndex(name.trim())
                .filter(brand -> !Boolean.TRUE.equals(brand.getActive()))
                .filter(brand -> currentBrandId == null || !currentBrandId.equals(brand.getId()))
                .ifPresent(brand -> {
                    throw new BrandInactiveException(brand.getName());
                });
    }
}
