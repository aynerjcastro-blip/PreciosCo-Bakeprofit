package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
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
 * Rankings de productos con conteos conocidos (HU-46, RF66, decisiones D1, D2 y D3). Todo se revierte
 * al terminar cada prueba. La base compartida puede tener más datos, así que se pide una lista larga y
 * se mira solo lo que cada prueba crea.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(classes = ProductRankingsIntegrationTest.PersistenceConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class ProductRankingsIntegrationTest {

    private static final int ALL = 100_000;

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
    void ordenaLosSeguidosPorConteoDesempataPorNombreYAplicaLasExclusionesDeD2() {
        Long leaf = insertLeafCategory();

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
        List<ProductRankingsRepository.Row> ranking = repository.findMostFollowed(ALL).stream()
                .filter(row -> mine.contains(row.getId()))
                .toList();

        assertThat(ranking).extracting(ProductRankingsRepository.Row::getId)
                .containsExactly(a, b, c);
        assertThat(ranking).extracting(ProductRankingsRepository.Row::getTotal)
                .containsExactly(3L, 2L, 2L);
        assertThat(ranking.getFirst().getCategory()).isEqualTo("HU-46 hoja");
        assertThat(ranking.getFirst().getBrand()).isNull();
    }

    @Test
    void ordenaLasBusquedasPorConteoFiltraPorPeriodoYExcluyeProductosInactivos() {
        Long leaf = insertLeafCategory();

        Long a = insertProduct("Busqueda HU46 A", leaf, true);
        Long b = insertProduct("Busqueda HU46 B", leaf, true);
        Long c = insertProduct("Busqueda HU46 C", leaf, true);
        Long inactiveProduct = insertProduct("Busqueda HU46 D inactivo", leaf, false);

        // A: 2 búsquedas hoy y 3 hace 20 días -> 2 en 7 días, 5 en 30 días
        insertSearches(a, 0, 2);
        insertSearches(a, 20, 3);
        // B: 3 búsquedas hace 1 día y 1 hace 100 días (fuera de 7 y de 30)
        insertSearches(b, 1, 3);
        insertSearches(b, 100, 1);
        // C: 3 búsquedas hace 2 días -> empata con B; B va primero por nombre
        insertSearches(c, 2, 3);
        // Un producto inactivo no aparece aunque tenga búsquedas
        insertSearches(inactiveProduct, 0, 10);

        Set<Long> mine = Set.of(a, b, c, inactiveProduct);
        OffsetDateTime now = OffsetDateTime.now();

        List<ProductRankingsRepository.Row> last7 = repository.findMostSearched(now.minusDays(7), ALL).stream()
                .filter(row -> mine.contains(row.getId()))
                .toList();
        assertThat(last7).extracting(ProductRankingsRepository.Row::getId).containsExactly(b, c, a);
        assertThat(last7).extracting(ProductRankingsRepository.Row::getTotal).containsExactly(3L, 3L, 2L);

        List<ProductRankingsRepository.Row> last30 = repository.findMostSearched(now.minusDays(30), ALL).stream()
                .filter(row -> mine.contains(row.getId()))
                .toList();
        assertThat(last30).extracting(ProductRankingsRepository.Row::getId).containsExactly(a, b, c);
        assertThat(last30).extracting(ProductRankingsRepository.Row::getTotal).containsExactly(5L, 3L, 3L);
    }

    private Long insertLeafCategory() {
        Long root = jdbc.queryForObject("""
                INSERT INTO categories(name, active, registration_date)
                VALUES (?, true, now()) RETURNING id
                """, Long.class, "HU-46 raiz " + UUID.randomUUID());
        return jdbc.queryForObject("""
                INSERT INTO categories(name, parent_id, active, registration_date)
                VALUES ('HU-46 hoja', ?, true, now()) RETURNING id
                """, Long.class, root);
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

    /** Inserta {@code count} búsquedas del producto, hechas hace {@code daysAgo} días. */
    private void insertSearches(Long productId, int daysAgo, int count) {
        for (int i = 0; i < count; i++) {
            jdbc.update("""
                    INSERT INTO product_search_events(product_id, searched_at)
                    VALUES (?, now() - make_interval(days => ?))
                    """, productId, daysAgo);
        }
    }
}