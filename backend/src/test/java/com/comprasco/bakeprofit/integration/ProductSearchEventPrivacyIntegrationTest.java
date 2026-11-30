package com.comprasco.bakeprofit.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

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

import com.comprasco.bakeprofit.metrics.repository.ProductSearchEventRepository;

/**
 * Privacidad de la tabla de búsquedas (HU-46, RF66, decisión D4): en la base real solo existen el
 * producto y la fecha. No escribe nada.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "SPRING_DATASOURCE_URL", matches = ".+")
@SpringBootTest(classes = ProductSearchEventPrivacyIntegrationTest.PersistenceConfiguration.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ProductSearchEventPrivacyIntegrationTest {

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan("com.comprasco.bakeprofit")
    @EnableJpaRepositories(basePackageClasses = ProductSearchEventRepository.class)
    static class PersistenceConfiguration {
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void laTablaSoloTieneProductoYFecha() {
        List<String> columns = jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'product_search_events'
                """, String.class);

        assertThat(columns).containsExactlyInAnyOrder("id", "product_id", "searched_at");
    }
}