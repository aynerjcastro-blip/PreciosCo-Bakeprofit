package com.comprasco.bakeprofit.auth.service;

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
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;

import com.comprasco.bakeprofit.auth.dto.AdminAuditEntryResponse;
import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AdminAuditLog;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.AdminAuditLogRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Historial de acciones administrativas (HU-44, RN-23 y RF48). */
@ExtendWith(MockitoExtension.class)
class AdminAuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-24T15:00:00Z");
    private static final Long ADMIN_ID = 1L;
    private static final Long USER_ID = 5L;

    @Mock
    private AdminAuditLogRepository auditRepository;
    @Mock
    private UserRepository userRepository;

    private AdminAuditService service;

    @BeforeEach
    void setUp() {
        service = new AdminAuditService(auditRepository, userRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private User account(Long id, String name, Role role) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setRole(role);
        return user;
    }

    @Test
    void registraQuienHizoQueYCuando() {
        service.record(ADMIN_ID, USER_ID, AdminAction.UPDATE, "name,email");

        ArgumentCaptor<AdminAuditLog> saved = ArgumentCaptor.forClass(AdminAuditLog.class);
        verify(auditRepository).save(saved.capture());
        AdminAuditLog entry = saved.getValue();
        assertThat(entry.getAdminId()).isEqualTo(ADMIN_ID);
        assertThat(entry.getTargetUserId()).isEqualTo(USER_ID);
        assertThat(entry.getAction()).isEqualTo(AdminAction.UPDATE);
        assertThat(entry.getDetails()).isEqualTo("name,email");
        assertThat(entry.getCreatedAt()).isEqualTo(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
    }

    @Test
    void elHistorialIncluyeElNombreDelAdministrador() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, "Ana", Role.USER)));
        AdminAuditLog entry = new AdminAuditLog(ADMIN_ID, USER_ID, AdminAction.DEACTIVATE, null,
                OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        when(auditRepository.findByTargetUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entry)));
        when(userRepository.findAllById(any())).thenReturn(List.of(account(ADMIN_ID, "Carlos Admin", Role.ADMIN)));

        PagedModel<AdminAuditEntryResponse> result = service.history(USER_ID, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        AdminAuditEntryResponse row = result.getContent().get(0);
        assertThat(row.adminId()).isEqualTo(ADMIN_ID);
        assertThat(row.adminName()).isEqualTo("Carlos Admin");
        assertThat(row.action()).isEqualTo(AdminAction.DEACTIVATE);
    }

    @Test
    void ordenaPorLoMasRecienteYAjustaElTamanoDePagina() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, "Ana", Role.USER)));
        when(auditRepository.findByTargetUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.history(USER_ID, -2, 500);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditRepository).findByTargetUserId(eq(USER_ID), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(AdminAuditService.MAX_PAGE_SIZE);
        assertThat(pageable.getSort().getOrderFor("createdAt").isDescending()).isTrue();
        assertThat(pageable.getSort().getOrderFor("id").isDescending()).isTrue();
    }

    @Test
    void elHistorialDeUnaCuentaEliminadaSiSePuedeConsultar() {
        User deleted = account(USER_ID, "Cuenta eliminada", Role.USER);
        deleted.setDeletedAt(OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(deleted));
        when(auditRepository.findByTargetUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PagedModel<AdminAuditEntryResponse> result = service.history(USER_ID, 0, 20);

        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void conUnaCuentaInexistenteResponde404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.history(99L, 0, 20)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void conUnaCuentaQueNoEsDeConsumidorResponde403() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(account(2L, "Otro Admin", Role.ADMIN)));

        assertThatThrownBy(() -> service.history(2L, 0, 20)).isInstanceOf(ForbiddenActionException.class);
    }
}