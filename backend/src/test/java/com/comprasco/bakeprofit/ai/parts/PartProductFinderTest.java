package com.comprasco.bakeprofit.ai.parts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.catalog.dto.ProductReferenceRow;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.price.dto.CatalogOfferRow;
import com.comprasco.bakeprofit.price.repository.PriceRepository;

class PartProductFinderTest {

    private final PartCatalogSearch search = mock(PartCatalogSearch.class);
    private final PriceRepository prices = mock(PriceRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private PartProductFinder finder;

    @BeforeEach
    void setUp() {
        finder = new PartProductFinder(search, prices, products);
        when(search.byReference(eq(""), anyInt())).thenReturn(List.of());
        when(search.byName(org.mockito.ArgumentMatchers.anyList(), anyInt())).thenReturn(List.of());
        when(products.findManufacturerRefsByIds(anyCollection())).thenReturn(List.of());
    }

    private static CatalogOfferRow row(Long id, String name, String store, String price) {
        return new CatalogOfferRow(id, name, null, "BOSCH", store, new BigDecimal(price), "https://t.example/" + id);
    }

    @Test
    void partsThatMentionTheVehicleComeFirst_andEachKeepsEveryStorePriceCheapestFirst() {
        PartRequest request = new PartRequest(true, "pastillas de freno", List.of("pastilla freno"),
                "Chevrolet", "Spark GT", 2015, "");
        when(search.byName(List.of("pastilla", "freno", "spark", "gt"), PartProductFinder.MAX_CANDIDATES))
                .thenReturn(List.of(2L));
        when(search.byName(List.of("pastilla", "freno"), PartProductFinder.MAX_CANDIDATES))
                .thenReturn(List.of(1L, 2L));
        when(prices.findCatalogOffersByProductIds(anyCollection())).thenReturn(List.of(
                row(1L, "Pastilla freno delantera universal", "Autoplanet", "40000"),
                row(2L, "Pastilla freno delantera Chevrolet Spark GT 2012-2017", "Zona Repuestera", "99000"),
                row(2L, "Pastilla freno delantera Chevrolet Spark GT 2012-2017", "Autoplanet", "85000")));

        List<PartProductFinder.PartOption> options = finder.find(request);

        assertThat(options).extracting(PartProductFinder.PartOption::productId).containsExactly(2L, 1L);
        assertThat(options.getFirst().vehicleMatch()).isTrue();
        assertThat(options.getFirst().offers()).extracting(PartProductFinder.StoreOffer::store)
                .containsExactly("Autoplanet", "Zona Repuestera");
        assertThat(options.get(1).vehicleMatch()).isFalse();
    }

    @Test
    void anExactReferenceWinsOverEverythingElse() {
        PartRequest request = new PartRequest(true, "filtro de aceite", List.of("filtro aceite"),
                "Mazda", "3", 0, "PE01-14-302A");
        when(search.byReference(eq("PE0114302A"), anyInt())).thenReturn(List.of(7L));
        when(search.byName(List.of("filtro", "aceite"), PartProductFinder.MAX_CANDIDATES))
                .thenReturn(List.of(5L, 7L));
        when(prices.findCatalogOffersByProductIds(anyCollection())).thenReturn(List.of(
                row(5L, "Filtro aceite Mazda 3", "Autoplanet", "20000"),
                row(7L, "Filtro aceite", "Importadora", "30000")));
        when(products.findManufacturerRefsByIds(anyCollection()))
                .thenReturn(List.of(new ProductReferenceRow(7L, "PE01-14-302A")));

        List<PartProductFinder.PartOption> options = finder.find(request);

        assertThat(options.getFirst().productId()).isEqualTo(7L);
        assertThat(options.getFirst().referenceMatch()).isTrue();
        assertThat(options.getFirst().reference()).isEqualTo("PE01-14-302A");
    }

    @Test
    void nothingFoundReturnsEmptyWithoutLoadingPrices() {
        assertThat(finder.find(new PartRequest(true, "bujía", List.of("bujia"), "", "", 0, ""))).isEmpty();
    }

    @Test
    void yearMatchesExactOrInsideARange() {
        assertThat(PartProductFinder.mentionsYear("Amortiguador Logan 2015", 2015)).isTrue();
        assertThat(PartProductFinder.mentionsYear("Amortiguador Logan 2012-2016", 2015)).isTrue();
        assertThat(PartProductFinder.mentionsYear("Amortiguador Logan 2012 a 2014", 2015)).isFalse();
    }
}
