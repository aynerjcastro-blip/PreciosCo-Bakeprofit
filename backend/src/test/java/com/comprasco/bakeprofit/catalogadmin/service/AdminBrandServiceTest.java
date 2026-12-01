package com.comprasco.bakeprofit.catalogadmin.service;


import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import static org.mockito.Mockito.verifyNoInteractions;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;
import org.springframework.test.util.ReflectionTestUtils;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.exception.BrandInUseException;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;
import com.comprasco.bakeprofit.catalog.service.BrandService;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandResponse;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminBrandSearchCriteria;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogRelationsRepository;

/** Administración de marcas: listado con conteos, y eliminar solo sin productos (HT-26, D3, D4, D6, D7). */
@ExtendWith(MockitoExtension.class)
class AdminBrandServiceTest {

    @Mock
    private BrandService brandService;
    @Mock
    private BrandRepository brandRepository;
    @Mock
    private CatalogRelationsRepository relations;

    private AdminBrandService service;
    private Brand diana;
    private Brand alqueria;
    @Mock
    private CatalogAuditService audit;

    
    

    @BeforeEach
    void setUp() {
        service = new AdminBrandService(brandService, brandRepository, relations, audit);
        diana = brandWithId(1L, "Diana");
        alqueria = brandWithId(2L, "Alquería");
    }

    @Test
    void elListadoTraeElEstadoYLosProductosDeCadaMarca() {
        alqueria.deactivate();
        when(brandRepository.findAll(ArgumentMatchers.<Specification<Brand>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(alqueria, diana), PageRequest.of(0, 20), 2));
        when(relations.countProductsByBrands(List.of(2L, 1L))).thenReturn(Map.of(2L, 12L));

        PagedModel<AdminBrandResponse> page = service.search(AdminBrandSearchCriteria.of(null, null), 0, 20);

        assertThat(page.getContent()).hasSize(2);
        AdminBrandResponse first = page.getContent().get(0);
        assertThat(first.name()).isEqualTo("Alquería");
        assertThat(first.active()).isFalse();
        assertThat(first.productCount()).isEqualTo(12L);
        AdminBrandResponse second = page.getContent().get(1);
        assertThat(second.active()).isTrue();
        assertThat(second.productCount()).isZero();
    }

    @Test
    void laPaginaYElTamanoSeAjustanYElOrdenEsDelMasRecienteAlMasAntiguo() {
        when(brandRepository.findAll(ArgumentMatchers.<Specification<Brand>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(relations.countProductsByBrands(List.of())).thenReturn(Map.of());

        service.search(AdminBrandSearchCriteria.of("dia", true), -3, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(brandRepository).findAll(ArgumentMatchers.<Specification<Brand>>any(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(AdminBrandService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getSort().toString())
                .isEqualTo("registrationDate: DESC,id: DESC");
    }

    @Test
void consultaYCrearDevuelvenLaMarcaConSusProductos() {
    when(brandService.findById(1L)).thenReturn(diana);
    when(brandService.create("Diana")).thenReturn(diana);
    when(relations.countProductsByBrand(1L)).thenReturn(3L);

    assertThat(service.findById(1L).productCount()).isEqualTo(3L);
    assertThat(service.create("Diana").id()).isEqualTo(1L);
    verify(audit).record(CatalogEntityType.BRAND, 1L, "Diana", AdminAction.CREATE, "nombre: (vacío) → «Diana»");

}


    @Test
void renombrarDelegaYAnotaElNombreAnteriorYElNuevo() {
    when(brandService.findById(1L)).thenReturn(diana);
    when(brandService.rename(1L, "Dianita")).thenAnswer(invocation -> {
        diana.rename("Dianita");
        return diana;
    });
    when(relations.countProductsByBrand(1L)).thenReturn(3L);

    AdminBrandResponse response = service.rename(1L, "Dianita");

    assertThat(response.name()).isEqualTo("Dianita");
    assertThat(response.productCount()).isEqualTo(3L);
    verify(audit).record(CatalogEntityType.BRAND, 1L, "Dianita", AdminAction.UPDATE,
            "nombre: «Diana» → «Dianita»");
}

    @Test
void renombrarConElMismoNombreNoAnotaNada() {
    when(brandService.findById(1L)).thenReturn(diana);
    when(brandService.rename(1L, "Diana")).thenReturn(diana);
    when(relations.countProductsByBrand(1L)).thenReturn(3L);

    service.rename(1L, "Diana");

    verifyNoInteractions(audit);
}


    @Test
void activarYDesactivarDelegan() {
    when(brandService.findById(1L)).thenReturn(diana);

    service.activate(1L);
    service.deactivate(1L);

    verify(brandService).activate(1L);
    verify(brandService).deactivate(1L);
    verify(audit).record(CatalogEntityType.BRAND, 1L, "Diana", AdminAction.ACTIVATE, null);
    verify(audit).record(CatalogEntityType.BRAND, 1L, "Diana", AdminAction.DEACTIVATE, null);
}

@Test
void unaMarcaSinProductosSeEliminaYQuedaEnElHistorial() {
    when(brandService.findById(1L)).thenReturn(diana);
    when(relations.countProductsByBrand(1L)).thenReturn(0L);

    service.delete(1L);

    verify(brandService).delete(1L);
    verify(audit).record(CatalogEntityType.BRAND, 1L, "Diana", AdminAction.DELETE, null);
}

    @Test
    void unaMarcaConProductosNoSeEliminaYElMensajeDiceCuantos() {
        when(brandService.findById(1L)).thenReturn(diana);
        when(relations.countProductsByBrand(1L)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(BrandInUseException.class)
                .hasMessageContaining("Diana")
                .hasMessageContaining("3 productos")
                .hasMessageContaining("Desactívala");
        verify(brandService, never()).delete(anyLong());
        verifyNoInteractions(audit);
    }

    @Test
    void conUnSoloProductoElMensajeVaEnSingular() {
        when(brandService.findById(1L)).thenReturn(diana);
        when(relations.countProductsByBrand(1L)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(1L))
                .hasMessageContaining("1 producto.");
    }

    @Test
    void unaMarcaSinProductosSeElimina() {
        when(brandService.findById(1L)).thenReturn(diana);
        when(relations.countProductsByBrand(1L)).thenReturn(0L);

        service.delete(1L);

        verify(brandService).delete(1L);
    }

    private static Brand brandWithId(Long id, String name) {
        Brand brand = Brand.named(name);
        ReflectionTestUtils.setField(brand, "id", id);
        return brand;
    }
}
