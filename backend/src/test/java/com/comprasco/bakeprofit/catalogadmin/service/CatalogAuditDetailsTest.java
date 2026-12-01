package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;

/** Texto de detalle del historial del catálogo (HT-26, D5). */
class CatalogAuditDetailsTest {

    @Test
    void anotaElValorAnteriorYElNuevoDeLosCamposQueCambiaron() {
        String details = CatalogAuditDetails.create()
                .change("nombre", "Diana", "Dianita")
                .change("sección", "Supermercado", "Supermercado")
                .build();

        assertThat(details).isEqualTo("nombre: «Diana» → «Dianita»");
    }

    @Test
    void variosCambiosSeSeparanConPuntoYComa() {
        String details = CatalogAuditDetails.create()
                .change("nombre", "D1", "D1 Express")
                .change("sección", "Supermercado", "Droguería")
                .build();

        assertThat(details).isEqualTo("nombre: «D1» → «D1 Express»; sección: «Supermercado» → «Droguería»");
    }

    @Test
    void sinCambiosNoHayDetalle() {
        assertThat(CatalogAuditDetails.create().change("nombre", "Diana", "Diana").build()).isNull();
    }

    @Test
    void unValorVacioSeMuestraComoVacioYUnTextoEnBlancoEsSinValor() {
        String details = CatalogAuditDetails.create()
                .change("marca", null, "Alquería")
                .change("referencia del fabricante", "  ", null)
                .build();

        assertThat(details).isEqualTo("marca: (vacío) → «Alquería»");
    }

    @Test
    void mildYMilConDecimalesSonElMismoContenidoNeto() {
        String details = CatalogAuditDetails.create()
                .change("contenido neto", new BigDecimal("1000"), new BigDecimal("1000.00"))
                .change("contenido neto", new BigDecimal("1000"), new BigDecimal("500.50"))
                .build();

        assertThat(details).isEqualTo("contenido neto: «1000» → «500.5»");
    }

    @Test
    void laCascadaAnotaSoloLoQueExisteConSuPlural() {
        String details = CatalogAuditDetails.create().cascade(List.of(
                new RelationCount("categoría hija", "categorías hijas", 4L),
                new RelationCount("producto", "productos", 120L),
                new RelationCount("tienda", "tiendas", 1L))).build();

        assertThat(details).isEqualTo("En cascada: 4 categorías hijas, 120 productos y 1 tienda");
    }

    @Test
    void unaCascadaSinNadaAfectadoNoAnotaNada() {
        String details = CatalogAuditDetails.create().cascade(List.of(
                new RelationCount("producto", "productos", 0L))).build();

        assertThat(details).isNull();
    }

    @Test
    void unDetalleMuyLargoSeRecortaAlLimiteDeLaColumna() {
        String details = CatalogAuditDetails.create()
                .change("nombre", "a".repeat(3000), "b")
                .build();

        assertThat(details).hasSize(CatalogAuditDetails.MAX_LENGTH).endsWith("…");
    }
}