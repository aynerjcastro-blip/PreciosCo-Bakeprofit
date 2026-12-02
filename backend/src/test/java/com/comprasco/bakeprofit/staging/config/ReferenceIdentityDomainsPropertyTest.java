package com.comprasco.bakeprofit.staging.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import com.comprasco.bakeprofit.ai.parts.PartsSection;

/**
 * El dominio de repuestos se compara con el nombre EXACTO de la categoría raíz, con tilde. Spring
 * lee los .properties en ISO-8859-1: una "ó" escrita tal cual en UTF-8 llegaría como "Ã³" y la
 * regla se apagaría en silencio. Esta prueba lee el archivo como lo hace Spring.
 */
class ReferenceIdentityDomainsPropertyTest {

    @ParameterizedTest
    @ValueSource(strings = { "application.properties", "application-docker.properties" })
    void sparePartsDomainIsTheRootCategoryNameWithItsAccent(String file) throws Exception {
        List<PropertySource<?>> sources = new PropertiesPropertySourceLoader()
                .load(file, new ClassPathResource(file));

        Object value = sources.getFirst().getProperty("preciosco.staging.reference-identity-domains");

        assertThat(String.valueOf(value)).isEqualTo("Repuestos automóviles").isEqualTo(PartsSection.ROOT_NAME);
    }
}
