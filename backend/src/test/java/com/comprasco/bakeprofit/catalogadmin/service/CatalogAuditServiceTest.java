package com.comprasco.bakeprofit.catalogadmin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.catalogadmin.dto.CatalogAuditEntryResponse;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogAuditLog;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogAuditLogRepository;

/** Historial del catálogo: responsable del token, fecha y consulta (HT-26, D5, RN-23). */
@ExtendWith(MockitoExtension.class)
class CatalogAuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T15:00:00Z");

    @Mock
    private CatalogAuditLogRepository auditRepository;
    @Mock
    private UserRepository userRepository;

    private CatalogAuditService service;
    private User admin;

    @BeforeEach
    void setUp() {
        service = new CatalogAuditService(auditRepository, userRepository, Clock.fixed(NOW, ZoneOffset.UTC));
        admin = new User();
        admin.setId(1L);
        admin.setName("Ana Admin");
        admin.setRole(Role.ADMIN);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registraQuienHizoQueSobreQueYCuando() {
        service.record(CatalogEntityType.STORE, 3L, "D1", AdminAction.UPDATE, "nombre: «D1» → «D1 Express»");

        ArgumentCaptor<CatalogAuditLog> saved = ArgumentCaptor.forClass(CatalogAuditLog.class);
        verify(auditRepository).save(saved.capture());
        CatalogAuditLog entry = saved.getValue();
        assertThat(entry.getAdminId()).isEqualTo(1L);
        assertThat(entry.getEntityType()).isEqualTo(CatalogEntityType.STORE);
        assertThat(entry.getEntityId()).isEqualTo(3L);
        assertThat(entry.getEntityName()).isEqualTo("D1");
        assertThat(entry.getAction()).isEqualTo(AdminAction.UPDATE);
        assertThat(entry.getDetails()).isEqualTo("nombre: «D1» → «D1 Express»");
        assertThat(entry.getCreatedAt()).isEqualTo(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    @Test
    void elResponsableSalDelTokenYSinSesionNoSeRegistraNada() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(() -> service.record(CatalogEntityType.BRAND, 1L, "Diana", AdminAction.DELETE, null))
                .isInstanceOf(UserNotFoundException.class);
        org.mockito.Mockito.verifyNoInteractions(auditRepository);
    }

    @Test
    void unNombreMasLargoQueLaColumnaSeRecorta() {
        service.record(CatalogEntityType.PRODUCT, 7L, "x".repeat(400), AdminAction.CREATE, null);

        ArgumentCaptor<CatalogAuditLog> saved = ArgumentCaptor.forClass(CatalogAuditLog.class);
        verify(auditRepository).save(saved.capture());
        assertThat(saved.getValue().getEntityName()).hasSize(255);
    }

    @Test
    void elHistorialIncluyeElNombreDelAdministradorYAunqueLaEntidadYaNoExista() {
        CatalogAuditLog deleted = new CatalogAuditLog(1L, CatalogEntityType.PRODUCT, 7L, "Leche entera",
                AdminAction.DELETE, null, OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        deleted.setId(10L);
        when(auditRepository.findByEntityTypeAndEntityId(eq(CatalogEntityType.PRODUCT), eq(7L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(deleted)));
        when(userRepository.findAllById(any())).thenReturn(List.of(admin));

        PagedModel<CatalogAuditEntryResponse> page = service.history(CatalogEntityType.PRODUCT, 7L, 0, 20);

        assertThat(page.getContent()).hasSize(1);
        CatalogAuditEntryResponse line = page.getContent().get(0);
        assertThat(line.adminName()).isEqualTo("Ana Admin");
        assertThat(line.entityName()).isEqualTo("Leche entera");
        assertThat(line.action()).isEqualTo(AdminAction.DELETE);
    }

    @Test
    void laPaginaYElTamanoSeAjustanYElOrdenEsDelMasRecienteAlMasAntiguo() {
        when(auditRepository.findByEntityTypeAndEntityId(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        service.history(CatalogEntityType.BRAND, 1L, -2, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(auditRepository).findByEntityTypeAndEntityId(eq(CatalogEntityType.BRAND), eq(1L), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(CatalogAuditService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("createdAt: DESC,id: DESC");
    }
}