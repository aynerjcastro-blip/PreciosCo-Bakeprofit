package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;

import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.entity.UnitBase;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategorySearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.CategoryLevel;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.repository.AdminCatalogSearchRepository;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.entity.Store;

/**
 * Listados del panel de categorías, tiendas y productos (HT-26, D7): paginación, orden y conteos de
 * relaciones de cada fila. El efecto de cada filtro sobre la base se prueba con datos reales.
 */
@ExtendWith(MockitoExtension.class)
class AdminCatalogSearchServiceTest {

    @Mock
    private com.comprasco.bakeprofit.price.repository.PriceRepository prices;
    @Mock
    private AdminCatalogSearchRepository search;
    @Mock
    private CatalogRelationsRepository relations;

    private AdminCatalogSearchService service;
    private Category root;
    private Category leaf;
    private Store store;
    private Product product;

    @BeforeEach
    void setUp() {
        service = new AdminCatalogSearchService(search, relations, prices);

        root = new Category();
        root.setId(1L);
        root.setName("Supermercado");

        leaf = new Category();
        leaf.setId(5L);
        leaf.setName("Granos");
        leaf.setParent(root);

        store = new Store();
        store.setId(3L);
        store.setName("D1");
        store.setCategory(root);

        product = new Product();
        product.setId(7L);
        product.setName("Arroz");
        product.setUnit("500 g");
        product.setCategory(leaf);
        product.setNetContent(new BigDecimal("500"));
        product.setUnitBase(UnitBase.G);
    }

    @Test
    void lasCategoriasLlegaConSusConteosYSinAvisosNiCascada() {
        when(search.categories(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(root, leaf), PageRequest.of(0, 20), 2));
        when(relations.relationsOfCategories(List.of(1L, 5L))).thenReturn(Map.of(
                1L, List.of(new RelationCount("categoría hija", "categorías hijas", 4L)),
                5L, List.of(new RelationCount("producto", "productos", 12L))));

        PagedModel<AdminCategoryResponse> page = service.categories(
                AdminCategorySearchCriteria.of(null, null, null), 0, 20);

        assertThat(page.getContent()).hasSize(2);
        AdminCategoryResponse first = page.getContent().get(0);
        assertThat(first.relations()).extracting(RelationCount::describe).containsExactly("4 categorías hijas");
        assertThat(first.cascade()).isEmpty();
        assertThat(first.cascadeWarning()).isNull();
        assertThat(first.renameWarnings()).isEmpty();
        AdminCategoryResponse second = page.getContent().get(1);
        assertThat(second.parentName()).isEqualTo("Supermercado");
        assertThat(second.relations()).extracting(RelationCount::describe).containsExactly("12 productos");
    }

    @Test
    void lasTiendasLlegaConSusConteos() {
        when(search.stores(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(store), PageRequest.of(0, 20), 1));
        when(relations.relationsOfStores(List.of(3L))).thenReturn(Map.of(
                3L, List.of(new RelationCount("precio", "precios", 120L))));

        PagedModel<AdminStoreResponse> page = service.stores(AdminStoreSearchCriteria.of("d1", true, 1L), 0, 20);

        AdminStoreResponse row = page.getContent().get(0);
        assertThat(row.name()).isEqualTo("D1");
        assertThat(row.categoryName()).isEqualTo("Supermercado");
        assertThat(row.relations()).extracting(RelationCount::describe).containsExactly("120 precios");
        assertThat(row.renameWarnings()).isEmpty();
    }

    @Test
    void losProductosLlegaConSusConteosYUnaFilaSinConteosQuedaVacia() {
        Product other = new Product();
        other.setId(8L);
        other.setName("Frijol");
        other.setCategory(leaf);
        other.setNetContent(new BigDecimal("500"));
        other.setUnitBase(UnitBase.G);
        when(search.products(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product, other), PageRequest.of(0, 20), 2));
        when(relations.relationsOfProducts(List.of(7L, 8L))).thenReturn(Map.of(
                7L, List.of(new RelationCount("precio", "precios", 3L))));

        PagedModel<AdminProductResponse> page = service.products(
                AdminProductSearchCriteria.of(null, null, 5L, null), 0, 20);

        assertThat(page.getContent().get(0).relations()).extracting(RelationCount::describe)
                .containsExactly("3 precios");
        assertThat(page.getContent().get(1).relations()).isEmpty();
    }

    @Test
    void cadaProductoTraeLaFotoDelPrecioMasBaratoQueTengaFoto_ySinFotoQuedaNula() {
        Product other = new Product();
        other.setId(8L);
        other.setName("Frijol");
        other.setCategory(leaf);
        when(search.products(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product, other), PageRequest.of(0, 20), 2));
        // La consulta viene ordenada por precio: gana la primera foto de cada producto
        when(prices.findCurrentImagesByProductIds(List.of(7L, 8L))).thenReturn(List.of(
                new com.comprasco.bakeprofit.price.dto.ProductImage(7L, "https://tienda.example/barata.jpg"),
                new com.comprasco.bakeprofit.price.dto.ProductImage(7L, "https://tienda.example/cara.jpg")));

        PagedModel<AdminProductResponse> page = service.products(
                AdminProductSearchCriteria.of(null, null, null, null), 0, 20);

        assertThat(page.getContent().get(0).imageUrl()).isEqualTo("https://tienda.example/barata.jpg");
        assertThat(page.getContent().get(1).imageUrl()).isNull();
    }

    @Test
    void unaPaginaVaciaNoConsultaConteos() {
        when(search.categories(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        PagedModel<AdminCategoryResponse> page = service.categories(
                AdminCategorySearchCriteria.of("zzz", false, CategoryLevel.ROOT), 0, 20);

        assertThat(page.getContent()).isEmpty();
        verify(relations).relationsOfCategories(List.of());
    }

    @Test
    void laPaginaYElTamanoSeAjustanYElOrdenEsDelMasRecienteAlMasAntiguo() {
        when(search.stores(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        service.stores(AdminStoreSearchCriteria.of(null, null, null), -3, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(search).stores(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(AdminCatalogSearchService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("registrationDate: DESC,id: DESC");
    }

    @Test
    void unTamanoCeroSeAjustaAUnoYElMaximoEsCincuenta() {
        when(search.products(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 1), 0));

        service.products(AdminProductSearchCriteria.of(null, null, null, null), 2, 0);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(search).products(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(1);
        assertThat(AdminCatalogSearchService.MAX_PAGE_SIZE).isEqualTo(50);
    }
}