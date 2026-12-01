package com.comprasco.bakeprofit.catalogadmin.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategorySearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.CategoryLevel;
import com.comprasco.bakeprofit.core.utils.SearchTerms;
import com.comprasco.bakeprofit.store.entity.Store;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/**
 * Filtros de los listados de categorías, tiendas y productos del panel (HT-26, D7). Los inactivos se
 * incluyen salvo que se filtre por estado. El texto no distingue tildes ni mayúsculas: la regla vive
 * en PostgreSQL ({@code lower(f_unaccent(...))}), a los dos lados de la comparación.
 */
public final class AdminCatalogSpecifications {

    private static final String UNACCENT_FUNCTION = "f_unaccent";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String ACTIVE = "active";
    private static final String PARENT = "parent";
    private static final String CATEGORY = "category";
    private static final String BRAND = "brand";

    private AdminCatalogSpecifications() {
    }

    public static Specification<Category> matching(AdminCategorySearchCriteria criteria) {
        List<Specification<Category>> conditions = new ArrayList<>();
        conditions.add(fetching(PARENT));
        addCommon(conditions, criteria.words(), criteria.active());
        if (criteria.level() == CategoryLevel.ROOT) {
            conditions.add((category, query, cb) -> cb.isNull(category.get(PARENT)));
        } else if (criteria.level() == CategoryLevel.LEAF) {
            conditions.add((category, query, cb) -> cb.isNotNull(category.get(PARENT)));
        }
        return Specification.allOf(conditions);
    }

    public static Specification<Store> matching(AdminStoreSearchCriteria criteria) {
        List<Specification<Store>> conditions = new ArrayList<>();
        conditions.add(fetching(CATEGORY));
        addCommon(conditions, criteria.words(), criteria.active());
        if (criteria.sectionId() != null) {
            conditions.add((store, query, cb) -> cb.equal(store.get(CATEGORY).get(ID), criteria.sectionId()));
        }
        return Specification.allOf(conditions);
    }

    public static Specification<Product> matching(AdminProductSearchCriteria criteria) {
        List<Specification<Product>> conditions = new ArrayList<>();
        conditions.add(fetching(CATEGORY, BRAND));
        addCommon(conditions, criteria.words(), criteria.active());
        if (criteria.categoryId() != null) {
            // Un producto siempre está en una hoja: con el id de una sección raíz entran todas sus hojas
            conditions.add((product, query, cb) -> {
                Path<Object> category = product.get(CATEGORY);
                return cb.or(
                        cb.equal(category.get(ID), criteria.categoryId()),
                        cb.equal(category.get(PARENT).get(ID), criteria.categoryId()));
            });
        }
        if (criteria.brandId() != null) {
            conditions.add((product, query, cb) -> cb.equal(product.get(BRAND).get(ID), criteria.brandId()));
        }
        return Specification.allOf(conditions);
    }

    private static <T> void addCommon(List<Specification<T>> conditions, List<String> words, Boolean active) {
        if (!words.isEmpty()) {
            conditions.add(nameContainsAll(words));
        }
        if (active != null) {
            conditions.add((root, query, cb) -> cb.equal(root.get(ACTIVE), active));
        }
    }

    /** Cada palabra está en el nombre, en cualquier orden, sin distinguir tildes ni mayúsculas. */
    private static <T> Specification<T> nameContainsAll(List<String> words) {
        return (root, query, cb) -> {
            Expression<String> comparableName = comparable(cb, root.<String>get(NAME));
            Predicate[] eachWord = words.stream()
                    .map(word -> cb.like(
                            comparableName,
                            comparable(cb, cb.literal(SearchTerms.containsPattern(word))),
                            SearchTerms.LIKE_ESCAPE))
                    .toArray(Predicate[]::new);
            return cb.and(eachWord);
        };
    }

    /**
     * Trae las relaciones que la fila muestra en la misma consulta, para no hacer una por fila. Solo en
     * la consulta de datos: la que cuenta el total no admite fetch.
     */
    private static <T> Specification<T> fetching(String... attributes) {
        return (root, query, cb) -> {
            if (query != null && query.getResultType().equals(root.getJavaType())) {
                for (String attribute : attributes) {
                    root.fetch(attribute, JoinType.LEFT);
                }
            }
            return cb.conjunction();
        };
    }

    private static Expression<String> comparable(CriteriaBuilder cb, Expression<String> text) {
        return cb.lower(cb.function(UNACCENT_FUNCTION, String.class, text));
    }
}