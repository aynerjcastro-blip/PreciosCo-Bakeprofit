package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Textos de los avisos del panel (HT-26, D6). */
class CatalogWarningsTest {

    @Test
    void elAvisoDeMarcaDiceCuantosProductosLaUsanEnPluralYEnSingular() {
        assertThat(CatalogWarnings.brandRename(3L)).contains("tiene 3 productos").contains("dejará de coincidir");
        assertThat(CatalogWarnings.brandRename(1L)).contains("tiene 1 producto;");
    }

    @Test
    void elAvisoDeTiendaDiceCuantosObjetivosDeScrapingLaBuscanPorNombre() {
        assertThat(CatalogWarnings.storeRename(2L))
                .contains("HT-08")
                .contains("tiene 2 objetivos de scraping")
                .contains("se apagará sin avisar");
        assertThat(CatalogWarnings.storeRename(1L)).contains("tiene 1 objetivo de scraping;");
    }

    @Test
    void elAvisoDeSeccionNombraElDominioYQueLasReglasSeApagan() {
        assertThat(CatalogWarnings.processorDomainRename("Repuestos"))
                .startsWith("«Repuestos»")
                .contains("se apagan en silencio");
    }

    @Test
    void elAvisoDeRaizExplicaLaCascadaYQueReactivarRevivaLoApagadoAMano() {
        assertThat(CatalogWarnings.rootCascade())
                .contains("en bloque")
                .contains("reactivan")
                .contains("a mano");
    }
}