package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Activar y desactivar cuentas de consumidores (HU-44, decisión 2: una sola acción). */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long USER_ID = 5L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminAuditService auditService;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, auditService);
    }

    private User account(Long id, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setName("Ana Pérez");
        user.setEmail("ana@correo.com");
        user.setRole(role);
        user.setActive(active);
        user.setFailedAttempts(0);
        return user;
    }

    @Test
    void desactivaLaCuentaDeUnConsumidor() {
        User user = account(USER_ID, Role.USER, true);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.deactivate(USER_ID, ADMIN_ID);

        assertThat(user.getActive()).isFalse();
        verify(userRepository).save(user);
        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.DEACTIVATE, null);
    }

    @Test
    void desactivarUnaCuentaYaInactivaNoHaceNada() {
        User user = account(USER_ID, Role.USER, false);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.deactivate(USER_ID, ADMIN_ID);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void unAdministradorNoPuedeDesactivarSuPropiaCuenta() {
        assertThatThrownBy(() -> service.deactivate(ADMIN_ID, ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessage("No puedes desactivar tu propia cuenta.");

        verifyNoInteractions(userRepository, auditService);
    }

    @Test
    void noSePuedeDesactivarUnaCuentaQueNoEsDeConsumidor() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(account(2L, Role.ADMIN, true)));

        assertThatThrownBy(() -> service.deactivate(2L, ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessage("Solo se pueden gestionar cuentas de consumidores.");

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void conUnaCuentaInexistenteResponde404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deactivate(99L, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.activate(99L, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);

        verifyNoInteractions(auditService);
    }

    @Test
    void activaLaCuentaYLimpiaElBloqueoPorIntentosFallidos() {
        User user = account(USER_ID, Role.USER, false);
        user.setFailedAttempts(5);
        user.setLockTime(LocalDateTime.of(2026, 11, 24, 14, 0));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.activate(USER_ID, ADMIN_ID);

        assertThat(user.getActive()).isTrue();
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockTime()).isNull();
        verify(userRepository).save(user);
        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.ACTIVATE, null);
    }

    @Test
    void activarUnaCuentaYaActivaYSinBloqueoNoHaceNada() {
        User user = account(USER_ID, Role.USER, true);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.activate(USER_ID, ADMIN_ID);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void unaCuentaEliminadaNoSePuedeActivarNiDesactivar() {
        User user = account(USER_ID, Role.USER, false);
        user.setDeletedAt(OffsetDateTime.parse("2026-11-23T10:00:00Z"));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.activate(USER_ID, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.deactivate(USER_ID, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void noSePuedeActivarUnaCuentaQueNoEsDeConsumidor() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(account(3L, Role.SUPPLIER, false)));

        assertThatThrownBy(() -> service.activate(3L, ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }
}