package com.comprasco.bakeprofit.catalogadmin.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategoryResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminCategorySearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminStoreSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.dto.CategoryLevel;
import com.comprasco.bakeprofit.catalogadmin.service.AdminCatalogSearchService;

/** Seguridad, rutas y armado de filtros de los listados del panel (HT-26, D7, RN-09). */
@ExtendWith(MockitoExtension.class)
class AdminCatalogSearchControllerTest {

    @Mock
    private AdminCatalogSearchService searchService;
    @InjectMocks
    private AdminCatalogSearchController controller;

    @Test
    void todoElControladorExigeElRolAdmin() {
        PreAuthorize rule = AdminCatalogSearchController.class.getAnnotation(PreAuthorize.class);

        assertThat(rule).isNotNull();
        assertThat(rule.value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void viveBajoElNamespaceDeAdministracionDelCatalogo() {
        RequestMapping mapping = AdminCatalogSearchController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/api/admin/catalog");
    }

    @Test
    void ofreceElListadoDeLasTresEntidades() {
        List<String> routes = Arrays.stream(AdminCatalogSearchController.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(GetMapping.class))
                .filter(Objects::nonNull)
                .map(mapping -> mapping.value()[0])
                .toList();

        assertThat(routes).containsExactlyInAnyOrder("/categories", "/stores", "/products");
    }

    @Test
    void lasCategoriasArmanLosFiltrosConElTextoEnPalabras() {
        when(searchService.categories(org.mockito.ArgumentMatchers.any(), eq(2), eq(10)))
                .thenReturn(new PagedModel<>(new PageImpl<AdminCategoryResponse>(List.of())));

        controller.categories("  granos  secos ", true, CategoryLevel.LEAF, 2, 10);

        ArgumentCaptor<AdminCategorySearchCriteria> criteria =
                ArgumentCaptor.forClass(AdminCategorySearchCriteria.class);
        verify(searchService).categories(criteria.capture(), eq(2), eq(10));
        assertThat(criteria.getValue().words()).containsExactly("granos", "secos");
        assertThat(criteria.getValue().active()).isTrue();
        assertThat(criteria.getValue().level()).isEqualTo(CategoryLevel.LEAF);
    }

    @Test
    void lasTiendasArmanLosFiltrosYSinFiltrosNoRestringenNada() {
        when(searchService.stores(org.mockito.ArgumentMatchers.any(), eq(0), eq(20)))
                .thenReturn(new PagedModel<>(new PageImpl<AdminStoreResponse>(List.of())));

        controller.stores(null, null, 1L, 0, 20);

        ArgumentCaptor<AdminStoreSearchCriteria> criteria = ArgumentCaptor.forClass(AdminStoreSearchCriteria.class);
        verify(searchService).stores(criteria.capture(), eq(0), eq(20));
        assertThat(criteria.getValue().words()).isEmpty();
        assertThat(criteria.getValue().active()).isNull();
        assertThat(criteria.getValue().sectionId()).isEqualTo(1L);
    }

    @Test
    void losProductosArmanLosFiltrosPorCategoriaYMarca() {
        when(searchService.products(org.mockito.ArgumentMatchers.any(), eq(0), eq(20)))
                .thenReturn(new PagedModel<>(new PageImpl<AdminProductResponse>(List.of())));

        controller.products("leche", false, 5L, 9L, 0, 20);

        ArgumentCaptor<AdminProductSearchCriteria> criteria =
                ArgumentCaptor.forClass(AdminProductSearchCriteria.class);
        verify(searchService).products(criteria.capture(), eq(0), eq(20));
        assertThat(criteria.getValue().words()).containsExactly("leche");
        assertThat(criteria.getValue().active()).isFalse();
        assertThat(criteria.getValue().categoryId()).isEqualTo(5L);
        assertThat(criteria.getValue().brandId()).isEqualTo(9L);
    }
}