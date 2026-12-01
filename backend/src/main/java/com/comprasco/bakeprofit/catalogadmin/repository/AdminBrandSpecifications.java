package com.comprasco.bakeprofit.catalogadmin.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandSearchCriteria;
import com.comprasco.bakeprofit.core.utils.SearchTerms;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

/** Filtros del listado de marcas del panel (HT-26, D7). Los inactivos se incluyen salvo que se filtre. */
public final class AdminBrandSpecifications {

    private static final String UNACCENT_FUNCTION = "f_unaccent";
    private static final String NAME = "name";
    private static final String ACTIVE = "active";

    private AdminBrandSpecifications() {
    }

    public static Specification<Brand> matching(AdminBrandSearchCriteria criteria) {
        List<Specification<Brand>> conditions = new ArrayList<>();
        if (!criteria.words().isEmpty()) {
            conditions.add(nameContainsAll(criteria.words()));
        }
        if (criteria.active() != null) {
            conditions.add((brand, query, cb) -> cb.equal(brand.get(ACTIVE), criteria.active()));
        }
        return Specification.allOf(conditions);
    }

    /** Cada palabra está en el nombre, en cualquier orden, sin distinguir tildes ni mayúsculas. */
    public static Specification<Brand> nameContainsAll(List<String> words) {
        return (brand, query, cb) -> {
            Expression<String> comparableName = comparable(cb, brand.get(NAME));
            Predicate[] eachWord = words.stream()
                    .map(word -> cb.like(
                            comparableName,
                            comparable(cb, cb.literal(SearchTerms.containsPattern(word))),
                            SearchTerms.LIKE_ESCAPE))
                    .toArray(Predicate[]::new);
            return cb.and(eachWord);
        };
    }

    private static Expression<String> comparable(CriteriaBuilder cb, Expression<String> text) {
        return cb.lower(cb.function(UNACCENT_FUNCTION, String.class, text));
    }
}
