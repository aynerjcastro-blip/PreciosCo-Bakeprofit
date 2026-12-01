package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalog.dto.CategoryResponse;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.repository.CategoryRepository;
import com.comprasco.bakeprofit.catalog.service.CategoryService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;
import com.comprasco.bakeprofit.store.rule.StoreDomainPolicy;

/**
 * Administración de categorías: delega en el servicio existente y devuelve la vista del panel con sus
 * conteos y avisos (HT-26, D2, D4, D5 y D6).
 */
@ExtendWith(MockitoExtension.class)
class AdminCategoryServiceTest {

    @Mock
    private CategoryService categoryService;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private CatalogRelationsRepository relations;
    @Mock
    private CatalogAuditService audit;
    @Mock
    private StoreDomainPolicy domainPolicy;

    private AdminCategoryService service;
    private Category root;
    private Category leaf;

    @BeforeEach
    void setUp() {
        service = new AdminCategoryService(categoryService, categoryRepository, relations, audit, domainPolicy);

        root = new Category();
        root.setId(1L);
        root.setName("Supermercado");

        leaf = new Category();
        leaf.setId(5L);
        leaf.setName("Granos");
        leaf.setParent(root);
    }

    @Test
    void consultaDevuelveLaVistaDelPanelConSuSeccionRaiz() {
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.findById(5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.name()).isEqualTo("Granos");
        assertThat(response.active()).isTrue();
        assertThat(response.parentId()).isEqualTo(1L);
        assertThat(response.parentName()).isEqualTo("Supermercado");
        assertThat(response.registrationDate()).isNotNull();
    }

    @Test
    void unaSeccionRaizNoTienePadreYTraeElAvisoDeCascada() {
        when(categoryService.findById(1L)).thenReturn(root);

        AdminCategoryResponse response = service.findById(1L);

        assertThat(response.parentId()).isNull();
        assertThat(response.parentName()).isNull();
        assertThat(response.cascadeWarning()).contains("reactivan", "a mano");
    }

    @Test
    void unaHojaNoTraeAvisoDeCascadaNiPreguntaPorElDominioDelProcesador() {
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.findById(5L);

        assertThat(response.cascadeWarning()).isNull();
        assertThat(response.renameWarnings()).isEmpty();
        verifyNoInteractions(domainPolicy);
    }

    @Test
    void elDetalleTraeLosConteosDeSusRelacionesYLoQueArrastraActivarlaODesactivarla() {
        when(categoryService.findById(1L)).thenReturn(root);
        when(relations.relationsOfCategory(1L)).thenReturn(List.of(
                new RelationCount("categoría hija", "categorías hijas", 4L),
                new RelationCount("producto", "productos", 0L),
                new RelationCount("tienda", "tiendas", 3L),
                new RelationCount("objetivo de scraping", "objetivos de scraping", 0L)));
        when(relations.cascadeOfCategory(1L)).thenReturn(List.of(
                new RelationCount("categoría hija", "categorías hijas", 4L),
                new RelationCount("producto", "productos", 120L),
                new RelationCount("tienda", "tiendas", 3L)));

        AdminCategoryResponse response = service.findById(1L);

        assertThat(response.relations()).hasSize(4);
        assertThat(response.relations().get(2).describe()).isEqualTo("3 tiendas");
        assertThat(response.cascade()).extracting(RelationCount::describe)
                .containsExactly("4 categorías hijas", "120 productos", "3 tiendas");
    }

    @Test
    void renombrarUnaRaizQueElProcesadorUsaComoDominioAvisaSinBloquear() {
        root.setName("Repuestos");
        when(categoryService.findById(1L)).thenReturn(root);
        when(domainPolicy.unmatchedDomains(List.of())).thenReturn(List.of("repuestos"));

        AdminCategoryResponse response = service.findById(1L);

        assertThat(response.renameWarnings()).hasSize(1);
        assertThat(response.renameWarnings().get(0)).contains("Repuestos").contains("reglas");
    }

    @Test
    void unaRaizQueNoEsDominioDelProcesadorNoAvisa() {
        when(categoryService.findById(1L)).thenReturn(root);
        when(domainPolicy.unmatchedDomains(List.of())).thenReturn(List.of("repuestos"));

        assertThat(service.findById(1L).renameWarnings()).isEmpty();
    }

    @Test
    void crearDelegaYDevuelveLaCategoriaRegistradaYAnotaElHistorial() {
        when(categoryService.create("Granos", 1L))
                .thenReturn(new CategoryResponse(5L, "Granos", true, 1L, "Supermercado"));
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.create("Granos", 1L);

        assertThat(response.id()).isEqualTo(5L);
        InOrder order = inOrder(categoryService);
        order.verify(categoryService).create("Granos", 1L);
        order.verify(categoryService).findById(5L);
        verify(audit).record(CatalogEntityType.CATEGORY, 5L, "Granos", AdminAction.CREATE,
                "nombre: (vacío) → «Granos»; sección raíz: (vacío) → «Supermercado»");
    }

    @Test
    void modificarDelegaYAnotaLosCamposQueCambiaron() {
        when(categoryService.findById(5L)).thenReturn(leaf);
        doAnswer(invocation -> {
            leaf.setName("Cereales");
            return null;
        }).when(categoryService).update(5L, "Cereales", 1L);

        AdminCategoryResponse response = service.update(5L, "Cereales", 1L);

        assertThat(response.name()).isEqualTo("Cereales");
        verify(categoryService).update(5L, "Cereales", 1L);
        verify(audit).record(CatalogEntityType.CATEGORY, 5L, "Cereales", AdminAction.UPDATE,
                "nombre: «Granos» → «Cereales»");
    }

    @Test
    void modificarSinCambiosNoAnotaNada() {
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.update(5L, "Granos", 1L);

        assertThat(response.name()).isEqualTo("Granos");
        verify(categoryService).update(5L, "Granos", 1L);
        verifyNoInteractions(audit);
    }

    @Test
    void activarYDesactivarUnaHojaDelegan() {
        when(categoryService.findById(5L)).thenReturn(leaf);

        service.activate(5L);
        service.deactivate(5L);

        verify(categoryService).activateCategory(5L);
        verify(categoryService).deactivateCategory(5L);
        verify(audit).record(CatalogEntityType.CATEGORY, 5L, "Granos", AdminAction.ACTIVATE, null);
        verify(audit).record(CatalogEntityType.CATEGORY, 5L, "Granos", AdminAction.DEACTIVATE, null);
    }

    @Test
    void desactivarUnaRaizAnotaUnaSolaLineaConElConteoDeLoAfectado() {
        when(categoryService.findById(1L)).thenReturn(root);
        when(relations.cascadeOfCategory(1L)).thenReturn(List.of(
                new RelationCount("categoría hija", "categorías hijas", 4L),
                new RelationCount("producto", "productos", 120L),
                new RelationCount("tienda", "tiendas", 0L)));

        service.deactivate(1L);

        verify(categoryService).deactivateCategory(1L);
        verify(audit).record(CatalogEntityType.CATEGORY, 1L, "Supermercado", AdminAction.DEACTIVATE,
                "En cascada: 4 categorías hijas y 120 productos");
    }

    @Test
    void leafSinRelacionesSeEliminaYSeConfirmaEnLaBase() {
        when(categoryService.findById(5L)).thenReturn(leaf);
        when(relations.relationsOfCategory(leaf.getId())).thenReturn(List.of(
                new RelationCount("a", "as", 0L), new RelationCount("b", "bs", 0L)));

        service.delete(leaf.getId());

        InOrder order = inOrder(categoryRepository);
        order.verify(categoryRepository).delete(leaf);
        order.verify(categoryRepository).flush();
        verify(audit).record(CatalogEntityType.CATEGORY, 5L, "Granos", AdminAction.DELETE, null);
    }

    @Test
    void leafConRelacionesNoSeEliminaYElMensajeDiceCualesYCuantas() {
        when(categoryService.findById(5L)).thenReturn(leaf);
        when(relations.relationsOfCategory(leaf.getId())).thenReturn(List.of(
                new RelationCount("producto", "productos", 2L), new RelationCount("tienda", "tiendas", 1L)));

        assertThatThrownBy(() -> service.delete(leaf.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("la categoría 'Granos'")
                .hasMessageContaining("2 productos")
                .hasMessageContaining("1 tienda")
                .hasMessageContaining(" y 1 tienda")
                .hasMessageContaining("Desactívala");
        verify(categoryRepository, never()).delete(any(Category.class));
        verifyNoInteractions(audit);
    }

    @Test
    void laLlaveForaneaDeLaBaseEsLaSegundaBarreraDeLaCategoryYNoDejaHistorial() {
        when(categoryService.findById(5L)).thenReturn(leaf);
        when(relations.relationsOfCategory(leaf.getId())).thenReturn(List.of());
        doThrow(new DataIntegrityViolationException("fk")).when(categoryRepository).flush();

        assertThatThrownBy(() -> service.delete(leaf.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("registros asociados")
                .hasMessageContaining("Granos");
        verifyNoInteractions(audit);
    }
}