package com.comprasco.bakeprofit.catalogadmin.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException.Kind;

/** Texto del 409 al eliminar con relaciones (HT-26, D4): qué la bloquea, cuántas son y qué hacer en su lugar. */
class EntityInUseExceptionTest {

    private static final RelationCount PRECIOS = new RelationCount("precio", "precios", 120L);
    private static final RelationCount OBJETIVOS = new RelationCount("objetivo de scraping", "objetivos de scraping", 1L);
    private static final RelationCount OFERTAS = new RelationCount("oferta capturada", "ofertas capturadas", 7L);

    @Test
    void conUnaSolaRelacionNoLlevaConjuncion() {
        EntityInUseException ex = new EntityInUseException(Kind.STORE, "D1", List.of(PRECIOS));

        assertThat(ex).hasMessage("No se puede eliminar la tienda 'D1': tiene 120 precios. Desactívala en su lugar.");
    }

    @Test
    void conVariasRelacionesLasSeparaConComasYUnaY() {
        EntityInUseException ex = new EntityInUseException(Kind.STORE, "D1", List.of(PRECIOS, OBJETIVOS, OFERTAS));

        assertThat(ex).hasMessageContaining("tiene 120 precios, 1 objetivo de scraping y 7 ofertas capturadas.");
        assertThat(ex.getBlockers()).containsExactly(PRECIOS, OBJETIVOS, OFERTAS);
    }

    @Test
    void elProductoSugiereDesactivarloEnMasculino() {
        EntityInUseException ex = new EntityInUseException(Kind.PRODUCT, "Leche", List.of(PRECIOS));

        assertThat(ex).hasMessageContaining("el producto 'Leche'").hasMessageContaining("Desactívalo en su lugar.");
    }

    @Test
    void sinConteoDiceQueTieneRegistrosAsociados() {
        EntityInUseException ex = new EntityInUseException(Kind.CATEGORY, "Granos");

        assertThat(ex).hasMessage(
                "No se puede eliminar la categoría 'Granos': tiene registros asociados. Desactívala en su lugar.");
        assertThat(ex.getBlockers()).isEmpty();
    }

    @Test
    void soloBloqueanLasRelacionesQueExisten() {
        RelationCount cero = new RelationCount("tienda", "tiendas", 0L);

        assertThat(RelationCount.blocking(List.of(cero, PRECIOS))).containsExactly(PRECIOS);
        assertThat(PRECIOS.describe()).isEqualTo("120 precios");
        assertThat(OBJETIVOS.describe()).isEqualTo("1 objetivo de scraping");
    }
}
