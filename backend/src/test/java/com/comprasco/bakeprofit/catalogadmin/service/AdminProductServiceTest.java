package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalog.dto.ProductResponse;
import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.catalog.entity.UnitBase;
import com.comprasco.bakeprofit.catalog.exception.BrandInactiveException;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalog.service.ProductService;
import com.comprasco.bakeprofit.catalog.util.Gtin;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalog.repository.ProductRepository;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/** Administración de productos: delega en el servicio existente y devuelve la vista del panel (HT-26, D2). */
@ExtendWith(MockitoExtension.class)
class AdminProductServiceTest {

    private static final String GTIN_14 = "07702552000141";

    @Mock
    private ProductService productService;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CatalogRelationsRepository relations;
    @Mock
    private BrandService brandService;

    private AdminProductService service;
    private Product product;
    private ProductRequest request;

    @BeforeEach
    void setUp() {
        service = new AdminProductService(productService, brandService, productRepository, relations);

        Category leaf = new Category();
        leaf.setId(5L);
        leaf.setName("Lácteos");

        product = new Product();
        product.setId(7L);
        product.setName("Leche entera");
        product.setUnit("1 L");
        product.setCategory(leaf);
        product.setBrand(Brand.named("Alquería"));
        product.setEan(GTIN_14);
        product.setNetContent(new BigDecimal("1000"));
        product.setUnitBase(UnitBase.ML);

        request = new ProductRequest("Leche entera", "1 L", 5L, "Alquería", null,
                new BigDecimal("1000"), UnitBase.ML, null);
    }

    @Test
    void consultaDevuelveLaVistaDelPanelConCategoriaMarcaEIdentidad() {
        when(productService.findById(7L)).thenReturn(product);

        AdminProductResponse response = service.findById(7L);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.name()).isEqualTo("Leche entera");
        assertThat(response.unit()).isEqualTo("1 L");
        assertThat(response.active()).isTrue();
        assertThat(response.requiresPrescription()).isFalse();
        assertThat(response.categoryId()).isEqualTo(5L);
        assertThat(response.categoryName()).isEqualTo("Lácteos");
        assertThat(response.brandName()).isEqualTo("Alquería");
        assertThat(response.ean()).isEqualTo(Gtin.toDisplay(GTIN_14));
        assertThat(response.netContent()).isEqualByComparingTo("1000");
        assertThat(response.unitBase()).isEqualTo(UnitBase.ML);
        assertThat(response.registrationDate()).isNotNull();
    }

    @Test
    void unProductoSinMarcaNiEanLosDevuelveVacios() {
        product.setBrand(null);
        product.setEan(null);
        when(productService.findById(7L)).thenReturn(product);

        AdminProductResponse response = service.findById(7L);

        assertThat(response.brandId()).isNull();
        assertThat(response.brandName()).isNull();
        assertThat(response.ean()).isNull();
    }

    @Test
    void crearDelegaYDevuelveElProductoRegistrado() {
        when(productService.create(request)).thenReturn(created(7L));
        when(productService.findById(7L)).thenReturn(product);

        AdminProductResponse response = service.create(request);

        assertThat(response.id()).isEqualTo(7L);
        InOrder order = inOrder(productService);
        order.verify(productService).create(request);
        order.verify(productService).findById(7L);
    }

    @Test
    void modificarDelegaYDevuelveElProductoActualizado() {
        when(productService.findById(7L)).thenReturn(product);

        AdminProductResponse response = service.update(7L, request);

        assertThat(response.name()).isEqualTo("Leche entera");
        verify(productService).update(7L, request);
    }

    @Test
    void activarYDesactivarDelegan() {
        service.activate(7L);
        service.deactivate(7L);

        verify(productService).activateProduct(7L);
        verify(productService).deactivateProduct(7L);
    }

    @Test
    void crearConUnaMarcaDesactivadaEsUnConflictoYNoCreaNada() {
        doThrow(new BrandInactiveException("Alquería")).when(brandService).ensureAssignable("Alquería", null);

        assertThatThrownBy(() -> service.create(request)).isInstanceOf(BrandInactiveException.class);
        verify(productService, never()).create(any());
    }

    @Test
    void modificarCambiandoAUnaMarcaDesactivadaEsUnConflictoYNoModificaNada() {
        when(productService.findById(7L)).thenReturn(product);
        doThrow(new BrandInactiveException("Alquería")).when(brandService).ensureAssignable("Alquería", null);

        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(BrandInactiveException.class);
        verify(productService, never()).update(any(), any());
    }

    @Test
    void modificarPasaLaMarcaActualDelProductoParaQueSePuedaSeguirEditando() {
        ReflectionTestUtils.setField(product.getBrand(), "id", 4L);
        when(productService.findById(7L)).thenReturn(product);

        service.update(7L, request);

        verify(brandService).ensureAssignable("Alquería", 4L);
        verify(productService).update(7L, request);
    }

    @Test
    void sinMarcaEnLaPeticionNoSeRevisaNinguna() {
        ProductRequest withoutBrand = new ProductRequest("Leche entera", "1 L", 5L, null, null, null, null, null);
        when(productService.create(withoutBrand)).thenReturn(created(7L));
        when(productService.findById(7L)).thenReturn(product);

        service.create(withoutBrand);

        verify(brandService, never()).ensureAssignable(any(), any());
    }

    private static ProductResponse created(Long id) {
        return new ProductResponse(id, "Leche entera", "1 L", true, "Lácteos", "Alquería", null, null, null,
                null, null, null, null, null, null, null);
    }

    @Test
    void productSinRelacionesSeEliminaYSeConfirmaEnLaBase() {
        
        when(productService.findById(7L)).thenReturn(product);
        when(relations.relationsOfProduct(product.getId())).thenReturn(List.of(
                new RelationCount("a", "as", 0L), new RelationCount("b", "bs", 0L)));

        service.delete(product.getId());

        InOrder order = inOrder(productRepository);
        order.verify(productRepository).delete(product);
        order.verify(productRepository).flush();
    }

    @Test
    void productConRelacionesNoSeEliminaYElMensajeDiceCualesYCuantas() {
        
        when(productService.findById(7L)).thenReturn(product);
        when(relations.relationsOfProduct(product.getId())).thenReturn(List.of(new RelationCount("precio", "precios", 4L), new RelationCount("seguimiento", "seguimientos", 1L)));

        assertThatThrownBy(() -> service.delete(product.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("el producto 'Leche entera'")
                .hasMessageContaining("4 precios")
                .hasMessageContaining("1 seguimiento")
                .hasMessageContaining(" y 1 seguimiento")
                .hasMessageContaining("Desactívalo");
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void laLlaveForaneaDeLaBaseEsLaSegundaBarreraDeLaProduct() {
        
        when(productService.findById(7L)).thenReturn(product);
        when(relations.relationsOfProduct(product.getId())).thenReturn(List.of());
        doThrow(new DataIntegrityViolationException("fk")).when(productRepository).flush();

        assertThatThrownBy(() -> service.delete(product.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("registros asociados")
                .hasMessageContaining("Leche entera");
    }
}
