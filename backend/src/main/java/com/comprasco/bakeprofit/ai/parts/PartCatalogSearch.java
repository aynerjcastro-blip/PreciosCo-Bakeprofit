package com.comprasco.bakeprofit.ai.parts;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.repository.CategoryRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductSpecifications;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

/**
 * Busca repuestos activos con precio en una tienda activa de la sección Repuestos, por palabras
 * del nombre o por referencia del fabricante. Selecciona solo el ID, como la búsqueda de recetas,
 * para no cargar entidades ni sus relaciones EAGER.
 */
@Component
public class PartCatalogSearch {

    private final EntityManager entityManager;
    private final CategoryRepository categoryRepository;
    private final AtomicReference<Long> sectionId = new AtomicReference<>();

    public PartCatalogSearch(EntityManager entityManager, CategoryRepository categoryRepository) {
        this.entityManager = entityManager;
        this.categoryRepository = categoryRepository;
    }

    /** Productos cuyo nombre contiene todas las palabras, del nombre más corto al más largo. */
    public List<Long> byName(List<String> words, int limit) {
        if (words.isEmpty()) {
            return List.of();
        }
        return ids(ProductSpecifications.nameContainsAll(words), limit);
    }

    /** Productos con esa referencia del fabricante ya normalizada (de cualquier marca). */
    public List<Long> byReference(String normalizedReference, int limit) {
        if (normalizedReference == null || normalizedReference.isEmpty()) {
            return List.of();
        }
        return ids((product, query, cb) -> cb.equal(product.get("manufacturerRefNorm"), normalizedReference),
                limit);
    }

    private List<Long> ids(Specification<Product> condition, int limit) {
        Long section = sectionId();
        if (section == null) {
            return List.of();
        }
        Specification<Product> spec = Specification.allOf(
                ProductSpecifications.isActive(), condition, ProductSpecifications.inSection(section));

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Long> query = cb.createQuery(Long.class);
        Root<Product> product = query.from(Product.class);
        query.select(product.<Long>get("id"))
                .where(spec.toPredicate(product, query, cb))
                .orderBy(cb.asc(cb.length(product.<String>get("name"))), cb.asc(product.get("id")));
        return entityManager.createQuery(query).setMaxResults(limit).getResultList();
    }

    /** ID de la categoría raíz de repuestos (no cambia: se guarda tras encontrarla). */
    private Long sectionId() {
        Long id = sectionId.get();
        if (id == null) {
            id = categoryRepository.findRootIdByName(PartsSection.ROOT_NAME).orElse(null);
            sectionId.set(id);
        }
        return id;
    }
}
