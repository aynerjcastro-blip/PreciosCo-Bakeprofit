package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.metrics.repository.ProductRankingsRepository;

/**
 * Ranking de productos más seguidos con conteos conocidos (HU-46, RF66, decisión D2). Todo se
 * revierte al terminar cada prueba.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(classes = ProductRankingsIntegrationTest.PersistenceConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class ProductRankingsIntegrationTest {

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan("com.comprasco.bakeprofit")
    @EnableJpaRepositories(basePackageClasses = ProductRankingsRepository.class)
    static class PersistenceConfiguration {
    }

    @Autowired
    private ProductRankingsRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void ordenaPorConteoDesempataPorNombreYAplicaLasExclusionesDeD2() {
        Long root = jdbc.queryForObject("""
                INSERT INTO categories(name, active, registration_date)
                VALUES (?, true, now()) RETURNING id
                """, Long.class, "HU-46 raiz " + UUID.randomUUID());
        Long leaf = jdbc.queryForObject("""
                INSERT INTO categories(name, parent_id, active, registration_date)
                VALUES ('HU-46 hoja', ?, true, now()) RETURNING id
                """, Long.class, root);

        Long u1 = insertUser("hu46-a", true, false);
        Long u2 = insertUser("hu46-b", true, false);
        Long u3 = insertUser("hu46-c", true, false);
        Long inactiveUser = insertUser("hu46-inactivo", false, false);
        Long deletedUser = insertUser("hu46-eliminado", true, true);

        Long a = insertProduct("Ranking HU46 A", leaf, true);
        Long b = insertProduct("Ranking HU46 B", leaf, true);
        Long c = insertProduct("Ranking HU46 C", leaf, true);
        Long inactiveProduct = insertProduct("Ranking HU46 D inactivo", leaf, false);
        Long onlyExcludedUsers = insertProduct("Ranking HU46 E", leaf, true);

        // A: 3 clientes activos; uno con el aviso pausado y otro bloqueado por el plan siguen contando.
        // La cuenta desactivada y la eliminada no suman.
        insertFollow(u1, a, true, false);
        insertFollow(u2, a, true, true);
        insertFollow(u3, a, false, false);
        insertFollow(inactiveUser, a, true, false);
        insertFollow(deletedUser, a, true, false);
        // B y C empatan con 2: B va primero por nombre
        insertFollow(u1, b, true, false);
        insertFollow(u2, b, true, false);
        insertFollow(u1, c, true, false);
        insertFollow(u2, c, true, false);
        // Un producto inactivo no aparece aunque tenga seguimientos
        insertFollow(u1, inactiveProduct, true, false);
        insertFollow(u2, inactiveProduct, true, false);
        insertFollow(u3, inactiveProduct, true, false);
        // Un producto solo seguido por cuentas excluidas no aparece
        insertFollow(inactiveUser, onlyExcludedUsers, true, false);
        insertFollow(deletedUser, onlyExcludedUsers, true, false);

        Set<Long> mine = Set.of(a, b, c, inactiveProduct, onlyExcludedUsers);
        // Límite grande: la base compartida puede tener más seguimientos que estos
        List<ProductRankingsRepository.Row> ranking = repository.findMostFollowed(100_000).stream()
                .filter(row -> mine.contains(row.getId()))
                .toList();

        assertThat(ranking).extracting(ProductRankingsRepository.Row::getId)
                .containsExactly(a, b, c);
        assertThat(ranking).extracting(ProductRankingsRepository.Row::getTotal)
                .containsExactly(3L, 2L, 2L);
        assertThat(ranking.getFirst().getCategory()).isEqualTo("HU-46 hoja");
        assertThat(ranking.getFirst().getBrand()).isNull();
    }

    private Long insertUser(String label, boolean active, boolean deleted) {
        return jdbc.queryForObject("""
                INSERT INTO users (name, email, role, active, password, registration_date,
                                   failed_attempts, auth_provider, ai_queries_used, ai_queries_reset_at,
                                   deleted_at)
                VALUES (?, ?, 'USER', ?, 'fixture', now(), 0, 'LOCAL', 0, now(),
                        CASE WHEN ? THEN now() ELSE NULL END)
                RETURNING id
                """, Long.class, "HU-46 " + label, label + "-" + UUID.randomUUID() + "@example.test",
                active, deleted);
    }

    private Long insertProduct(String name, Long leaf, boolean active) {
        return jdbc.queryForObject("""
                INSERT INTO products(name, category_id, active, registration_date)
                VALUES (?, ?, ?, now()) RETURNING id
                """, Long.class, name, leaf, active);
    }

    private void insertFollow(Long userId, Long productId, boolean notificationActive, boolean blockedByPlan) {
        jdbc.update("""
                INSERT INTO follows(user_id, product_id, notification_active, registration_date,
                                    alert_active_since, blocked_by_plan)
                VALUES (?, ?, ?, now(), now(), ?)
                """, userId, productId, notificationActive, blockedByPlan);
    }
}