package com.comprasco.bakeprofit.auth.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.comprasco.bakeprofit.auth.dto.AdminUserSearchCriteria;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.core.utils.SearchTerms;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

/**
 * Condiciones del listado de clientes del administrador (HU-44, RF40), una por filtro.
 * Un «cliente» es una cuenta USER que no fue eliminada: las cuentas ADMIN, SUPPLIER y las
 * anonimizadas nunca aparecen, aunque no se pida ningún filtro.
 */
public final class UserSpecifications {

    // Envoltorio IMMUTABLE de unaccent (scripts/2026-11-scrum140-busqueda-sin-tildes.sql)
    private static final String UNACCENT_FUNCTION = "f_unaccent";

    private static final String NAME = "name";
    private static final String EMAIL = "email";
    private static final String ROLE = "role";
    private static final String ACTIVE = "active";
    private static final String PLAN = "plan";
    private static final String DELETED_AT = "deletedAt";

    private UserSpecifications() {
    }

    /** Une la condición fija de «cliente» con los filtros pedidos. */
    public static Specification<User> consumers(AdminUserSearchCriteria criteria) {
        List<Specification<User>> conditions = new ArrayList<>();
        conditions.add(isConsumer());
        conditions.add(isNotDeleted());
        if (!criteria.words().isEmpty()) {
            conditions.add(nameOrEmailContainsAll(criteria.words()));
        }
        if (criteria.active() != null) {
            conditions.add(hasActive(criteria.active()));
        }
        if (criteria.plan() != null) {
            conditions.add(hasPlan(criteria.plan()));
        }
        return Specification.allOf(conditions);
    }

    public static Specification<User> isConsumer() {
        return (user, query, cb) -> cb.equal(user.get(ROLE), Role.USER);
    }

    public static Specification<User> isNotDeleted() {
        return (user, query, cb) -> cb.isNull(user.get(DELETED_AT));
    }

    public static Specification<User> hasActive(boolean active) {
        return (user, query, cb) -> cb.equal(user.get(ACTIVE), active);
    }

    public static Specification<User> hasPlan(Plan plan) {
        return (user, query, cb) -> cb.equal(user.get(PLAN), plan);
    }

    /** Registrado en [from, to): desde {@code from} inclusive hasta antes de {@code to}. */
    public static Specification<User> registeredBetween(java.time.LocalDateTime from, java.time.LocalDateTime to) {
        return (user, query, cb) -> cb.and(
                cb.greaterThanOrEqualTo(user.get("registrationDate"), from),
                cb.lessThan(user.get("registrationDate"), to));
    }

    /**
     * Cada palabra está en el nombre o en el correo, en cualquier orden, sin distinguir tildes
     * ni mayúsculas: "perez" encuentra "Ana Pérez" y "ana gmail" encuentra a ana@gmail.com.
     */
    public static Specification<User> nameOrEmailContainsAll(List<String> words) {
        return (user, query, cb) -> {
            Expression<String> comparableName = comparable(cb, user.get(NAME));
            Expression<String> comparableEmail = comparable(cb, user.get(EMAIL));
            Predicate[] eachWord = words.stream()
                    .map(word -> {
                        Expression<String> pattern = comparable(cb, cb.literal(SearchTerms.containsPattern(word)));
                        return cb.or(
                                cb.like(comparableName, pattern, SearchTerms.LIKE_ESCAPE),
                                cb.like(comparableEmail, pattern, SearchTerms.LIKE_ESCAPE));
                    })
                    .toArray(Predicate[]::new);
            return cb.and(eachWord);
        };
    }

    private static Expression<String> comparable(CriteriaBuilder cb, Expression<String> text) {
        return cb.lower(cb.function(UNACCENT_FUNCTION, String.class, text));
    }
}