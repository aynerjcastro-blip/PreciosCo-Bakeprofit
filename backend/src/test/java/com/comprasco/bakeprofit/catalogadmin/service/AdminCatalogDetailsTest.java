package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.entity.UnitBase;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.service.ProductService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.entity.Store;
import com.comprasco.bakeprofit.store.repository.StoreRepository;
import com.comprasco.bakeprofit.store.service.StoreService;

/**
 * Detalle de marcas, tiendas y productos con los conteos de sus relaciones y los avisos de renombre
 * (HT-26, D6). Los avisos advierten: el detalle siempre se devuelve y nada se bloquea.
 */
@ExtendWith(MockitoExtension.class)
class AdminCatalogDetailsTest {

    @Mock
    private BrandService brandService;
    @Mock
    private BrandRepository brandRepository;
    @Mock
    private StoreService storeService;
    @Mock
    private StoreRepository storeRepository;
    @Mock
    private ProductService productService;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CatalogRelationsRepository relations;
    @Mock
    private CatalogAuditService audit;

    private AdminBrandService brands;
    private AdminStoreService stores;
    private AdminProductService products;

    private Brand diana;
    private Store store;
    private Product product;

    @BeforeEach
    void setUp() {
        brands = new AdminBrandService(brandService, brandRepository, relations, audit);
        stores = new AdminStoreService(storeService, storeRepository, relations, audit);
        products = new AdminProductService(productService, brandService, productRepository, relations, audit);

        diana = Brand.named("Diana");
        ReflectionTestUtils.setField(diana, "id", 1L);

        Category root = new Category();
        root.setId(1L);
        root.setName("Supermercado");
        store = new Store();
        store.setId(3L);
        store.setName("D1");
        store.setCategory(root);

        Category leaf = new Category();
        leaf.setId(5L);
        leaf.setName("Lácteos");
        product = new Product();
        product.setId(7L);
        product.setName("Leche entera");
        product.setUnit("1 L");
        product.setCategory(leaf);
        product.setNetContent(new BigDecimal("1000"));
        product.setUnitBase(UnitBase.ML);
    }

    @Test
    void unaMarcaConProductosAvisaAlRenombrarPeroSeDevuelveIgual() {
        when(brandService.findById(1L)).thenReturn(diana);
        when(relations.countProductsByBrand(1L)).thenReturn(3L);

        AdminBrandResponse response = brands.findById(1L);

        assertThat(response.productCount()).isEqualTo(3L);
        assertThat(response.renameWarnings()).hasSize(1);
        assertThat(response.renameWarnings().get(0)).contains("tiene 3 productos");
    }

    @Test
    void unaMarcaSinProductosNoAvisa() {
        when(brandService.findById(1L)).thenReturn(diana);
        when(relations.countProductsByBrand(1L)).thenReturn(0L);

        assertThat(brands.findById(1L).renameWarnings()).isEmpty();
    }

    @Test
    void unaTiendaConObjetivosDeScrapingAvisaAlRenombrarYTraeSusConteos() {
        when(storeService.findById(3L)).thenReturn(store);
        when(relations.relationsOfStore(3L)).thenReturn(List.of(
                new RelationCount("precio", "precios", 120L),
                new RelationCount(RelationCount.SCRAPE_TARGET, RelationCount.SCRAPE_TARGETS, 2L)));

        AdminStoreResponse response = stores.findById(3L);

        assertThat(response.relations()).extracting(RelationCount::describe)
                .containsExactly("120 precios", "2 objetivos de scraping");
        assertThat(response.renameWarnings()).hasSize(1);
        assertThat(response.renameWarnings().get(0)).contains("tiene 2 objetivos de scraping");
    }

    @Test
    void unaTiendaSinObjetivosDeScrapingNoAvisaAunqueTengaPrecios() {
        when(storeService.findById(3L)).thenReturn(store);
        when(relations.relationsOfStore(3L)).thenReturn(List.of(
                new RelationCount("precio", "precios", 120L),
                new RelationCount(RelationCount.SCRAPE_TARGET, RelationCount.SCRAPE_TARGETS, 0L)));

        assertThat(stores.findById(3L).renameWarnings()).isEmpty();
    }

    @Test
    void unProductoTraeLosConteosDeSusRelaciones() {
        when(productService.findById(7L)).thenReturn(product);
        when(relations.relationsOfProduct(7L)).thenReturn(List.of(
                new RelationCount("precio", "precios", 4L),
                new RelationCount("seguimiento", "seguimientos", 1L)));

        AdminProductResponse response = products.findById(7L);

        assertThat(response.relations()).extracting(RelationCount::describe)
                .containsExactly("4 precios", "1 seguimiento");
    }
}