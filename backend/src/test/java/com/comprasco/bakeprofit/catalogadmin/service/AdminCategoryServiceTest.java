package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.comprasco.bakeprofit.catalog.dto.CategoryResponse;
import com.comprasco.bakeprofit.catalog.entity.Category;
import com.comprasco.bakeprofit.catalog.service.CategoryService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalog.repository.CategoryRepository;
import com.comprasco.bakeprofit.catalogadmin.dto.RelationCount;
import com.comprasco.bakeprofit.catalogadmin.exception.EntityInUseException;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/** Administración de categorías: delega en el servicio existente y devuelve la vista del panel (HT-26, D2). */
@ExtendWith(MockitoExtension.class)
class AdminCategoryServiceTest {

    @Mock
    private CategoryService categoryService;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private CatalogRelationsRepository relations;

    private AdminCategoryService service;
    private Category root;
    private Category leaf;

    @BeforeEach
    void setUp() {
        service = new AdminCategoryService(categoryService, categoryRepository, relations);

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
    void unaSeccionRaizNoTienePadre() {
        when(categoryService.findById(1L)).thenReturn(root);

        AdminCategoryResponse response = service.findById(1L);

        assertThat(response.parentId()).isNull();
        assertThat(response.parentName()).isNull();
    }

    @Test
    void crearDelegaYDevuelveLaCategoriaRegistrada() {
        when(categoryService.create("Granos", 1L))
                .thenReturn(new CategoryResponse(5L, "Granos", true, 1L, "Supermercado"));
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.create("Granos", 1L);

        assertThat(response.id()).isEqualTo(5L);
        InOrder order = inOrder(categoryService);
        order.verify(categoryService).create("Granos", 1L);
        order.verify(categoryService).findById(5L);
    }

    @Test
    void modificarDelegaYDevuelveLaCategoriaActualizada() {
        when(categoryService.findById(5L)).thenReturn(leaf);

        AdminCategoryResponse response = service.update(5L, "Granos", 1L);

        assertThat(response.name()).isEqualTo("Granos");
        verify(categoryService).update(5L, "Granos", 1L);
    }

    @Test
    void activarYDesactivarDelegan() {
        service.activate(5L);
        service.deactivate(5L);

        verify(categoryService).activateCategory(5L);
        verify(categoryService).deactivateCategory(5L);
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
    }

    @Test
    void leafConRelacionesNoSeEliminaYElMensajeDiceCualesYCuantas() {
        
        when(categoryService.findById(5L)).thenReturn(leaf);
        when(relations.relationsOfCategory(leaf.getId())).thenReturn(List.of(new RelationCount("producto", "productos", 2L), new RelationCount("tienda", "tiendas", 1L)));

        assertThatThrownBy(() -> service.delete(leaf.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("la categoría 'Granos'")
                .hasMessageContaining("2 productos")
                .hasMessageContaining("1 tienda")
                .hasMessageContaining(" y 1 tienda")
                .hasMessageContaining("Desactívala");
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    @Test
    void laLlaveForaneaDeLaBaseEsLaSegundaBarreraDeLaCategory() {
        
        when(categoryService.findById(5L)).thenReturn(leaf);
        when(relations.relationsOfCategory(leaf.getId())).thenReturn(List.of());
        doThrow(new DataIntegrityViolationException("fk")).when(categoryRepository).flush();

        assertThatThrownBy(() -> service.delete(leaf.getId()))
                .isInstanceOf(EntityInUseException.class)
                .hasMessageContaining("registros asociados")
                .hasMessageContaining("Granos");
    }
}
