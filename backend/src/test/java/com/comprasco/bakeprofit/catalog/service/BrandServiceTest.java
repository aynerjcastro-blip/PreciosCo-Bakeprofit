package com.comprasco.bakeprofit.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.comprasco.bakeprofit.catalog.entity.Brand;
import com.comprasco.bakeprofit.catalog.exception.BrandAlreadyExistsException;
import com.comprasco.bakeprofit.catalog.exception.BrandInUseException;
import com.comprasco.bakeprofit.catalog.exception.BrandInactiveException;
import com.comprasco.bakeprofit.catalog.exception.BrandNotFoundException;
import com.comprasco.bakeprofit.catalog.repository.BrandRepository;


/**
 * Orden y datos con los que BrandService usa el repositorio. Que dos peticiones
 * simultáneas obtengan la misma marca solo se puede probar contra PostgreSQL:
 * ver BrandConcurrencyIntegrationTest.
 */
@ExtendWith(MockitoExtension.class)
class BrandServiceTest {

    private static final String TRIMMED_NAME = "Diana";

    @Mock
    private BrandRepository brandRepository;

    private BrandService brandService;

    @BeforeEach
    void setUp() {
        brandService = new BrandService(brandRepository);
    }

    @Test
    void insertaYBuscaConElNombreRecortado() {
        Brand diana = Brand.named(TRIMMED_NAME);
        when(brandRepository.findByNameMatchingIndex(TRIMMED_NAME)).thenReturn(Optional.of(diana));

        Brand resolved = brandService.resolveByName("  Diana ");

        assertThat(resolved).isSameAs(diana);
        InOrder order = inOrder(brandRepository);
        order.verify(brandRepository).insertIfAbsent(TRIMMED_NAME);
        order.verify(brandRepository).findByNameMatchingIndex(TRIMMED_NAME);
        order.verifyNoMoreInteractions();
    }

    @Test
    void siNoLaEncuentraDespuesDeInsertarFallaConUnErrorClaro() {
        when(brandRepository.findByNameMatchingIndex(TRIMMED_NAME)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> brandService.resolveByName(TRIMMED_NAME))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(TRIMMED_NAME);
    }

    // ---- Administración de marcas (HT-26, D3) ----

    @Test
    void crearInsertaYDevuelveLaMarcaNueva() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.insertIfAbsent(TRIMMED_NAME)).thenReturn(1);
        when(brandRepository.findByNameMatchingIndex(TRIMMED_NAME)).thenReturn(Optional.of(diana));

        Brand created = brandService.create("  Diana ");

        assertThat(created).isSameAs(diana);
    }

    @Test
    void crearConUnNombreQueYaExisteEsUnConflictoYNoBusca() {
        when(brandRepository.insertIfAbsent(TRIMMED_NAME)).thenReturn(0);

        assertThatThrownBy(() -> brandService.create(" Diana "))
                .isInstanceOf(BrandAlreadyExistsException.class)
                .hasMessageContaining(TRIMMED_NAME);
        verify(brandRepository, never()).findByNameMatchingIndex(any());
    }

    @Test
    void consultarUnaMarcaQueNoExisteEsNoEncontrada() {
        when(brandRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> brandService.findById(9L)).isInstanceOf(BrandNotFoundException.class);
    }

    @Test
    void renombrarCambiaElNombreRecortadoYGuarda() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));
        when(brandRepository.existsOtherWithName("Dianita", 4L)).thenReturn(false);
        when(brandRepository.saveAndFlush(diana)).thenReturn(diana);

        Brand renamed = brandService.rename(4L, "  Dianita ");

        assertThat(renamed.getName()).isEqualTo("Dianita");
    }

    @Test
    void renombrarAUnNombreDeOtraMarcaEsUnConflictoYNoGuarda() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));
        when(brandRepository.existsOtherWithName("Alquería", 4L)).thenReturn(true);

        assertThatThrownBy(() -> brandService.rename(4L, "Alquería"))
                .isInstanceOf(BrandAlreadyExistsException.class);
        assertThat(diana.getName()).isEqualTo(TRIMMED_NAME);
        verify(brandRepository, never()).saveAndFlush(any());
    }

    @Test
    void siElIndiceUnicoSeAdelantaAlRenombrarTambienEsUnConflicto() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));
        when(brandRepository.existsOtherWithName("Alquería", 4L)).thenReturn(false);
        when(brandRepository.saveAndFlush(diana)).thenThrow(new DataIntegrityViolationException("uq_brands_name"));

        assertThatThrownBy(() -> brandService.rename(4L, "Alquería"))
                .isInstanceOf(BrandAlreadyExistsException.class);
    }

    @Test
    void activarYDesactivarCambianElEstado() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));

        brandService.deactivate(4L);
        assertThat(diana.getActive()).isFalse();

        brandService.activate(4L);
        assertThat(diana.getActive()).isTrue();
    }

    @Test
    void eliminarBorraLaMarcaYForzaLaEscrituraParaVerLaLlaveForanea() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));

        brandService.delete(4L);

        InOrder order = inOrder(brandRepository);
        order.verify(brandRepository).delete(diana);
        order.verify(brandRepository).flush();
    }

    @Test
    void siLaLlaveForaneaDetieneElBorradoEsUnConflictoDeMarcaEnUso() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        when(brandRepository.findById(4L)).thenReturn(Optional.of(diana));
        doThrow(new DataIntegrityViolationException("fk_products_brands")).when(brandRepository).flush();

        assertThatThrownBy(() -> brandService.delete(4L))
                .isInstanceOf(BrandInUseException.class)
                .hasMessageContaining(TRIMMED_NAME);
    }

    @Test
    void unaMarcaDesactivadaNoSePuedeAsignar() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        diana.deactivate();
        when(brandRepository.findByNameMatchingIndex(TRIMMED_NAME)).thenReturn(Optional.of(diana));

        assertThatThrownBy(() -> brandService.ensureAssignable(" Diana ", null))
                .isInstanceOf(BrandInactiveException.class)
                .hasMessageContaining(TRIMMED_NAME);
        assertThatThrownBy(() -> brandService.ensureAssignable(TRIMMED_NAME, 99L))
                .isInstanceOf(BrandInactiveException.class);
    }

    @Test
    void unProductoQueYaTeniaLaMarcaDesactivadaSigueSiendoEditable() {
        Brand diana = brandWithId(4L, TRIMMED_NAME);
        diana.deactivate();
        when(brandRepository.findByNameMatchingIndex(TRIMMED_NAME)).thenReturn(Optional.of(diana));

        brandService.ensureAssignable(TRIMMED_NAME, 4L);
    }

    @Test
    void unaMarcaActivaOQueTodaviaNoExisteSePuedeAsignar() {
        Brand activa = brandWithId(5L, "Alquería");
        when(brandRepository.findByNameMatchingIndex("Alquería")).thenReturn(Optional.of(activa));
        when(brandRepository.findByNameMatchingIndex("Marca nueva")).thenReturn(Optional.empty());

        brandService.ensureAssignable("Alquería", null);
        brandService.ensureAssignable("Marca nueva", null);
    }

    private static Brand brandWithId(Long id, String name) {
        Brand brand = Brand.named(name);
        ReflectionTestUtils.setField(brand, "id", id);
        return brand;
    }
}