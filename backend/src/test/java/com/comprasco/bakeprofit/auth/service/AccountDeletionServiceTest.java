package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.PasswordResetTokenRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;
import com.comprasco.bakeprofit.notification.repository.NotificationRepository;

/** Eliminación lógica de cuentas (DP-54, opción B): anonimiza, borra datos de uso y registra al responsable. */
@ExtendWith(MockitoExtension.class)
class AccountDeletionServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long USER_ID = 5L;
    private static final String CLAVE = "Secreta1234";

    @Mock
    private UserRepository userRepository;
    @Mock
    private FollowRepository followRepository;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private AdminAuditService auditService;

    // Codificador real y con coste bajo; reloj fijo para comparar la fecha de eliminación
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), ZoneOffset.UTC);

    private AccountDeletionService service;

    @BeforeEach
    void setUp() {
        service = new AccountDeletionService(
                userRepository, followRepository, notificationRepository, tokenRepository,
                encoder, auditService, clock);
    }

    private User account(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setName("Ana Pérez");
        user.setEmail("ana@correo.com");
        user.setRole(role);
        user.setActive(true);
        user.setPassword(encoder.encode(CLAVE));
        user.setFailedAttempts(3);
        user.setLockTime(LocalDateTime.of(2026, 11, 24, 14, 0));
        return user;
    }

    @Test
    void anonimizaLaCuentaYRegistraAlResponsable() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.deleteAccount(USER_ID, ADMIN_ID);

        assertThat(user.getName()).isEqualTo("Cuenta eliminada");
        assertThat(user.getEmail()).isEqualTo("eliminada-5@preciosco.invalid");
        assertThat(user.getActive()).isFalse();
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockTime()).isNull();
        assertThat(user.getDeletedAt()).isEqualTo(OffsetDateTime.now(clock));
        assertThat(user.getDeletedBy()).isEqualTo(ADMIN_ID);
        // La contraseña original ya no sirve
        assertThat(encoder.matches(CLAVE, user.getPassword())).isFalse();
        verify(userRepository).save(user);
    }

    @Test
    void registraLaEliminacionEnElHistorial() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, Role.USER)));

        service.deleteAccount(USER_ID, ADMIN_ID);

        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.DELETE, null);
    }

    @Test
    void borraSeguimientosAvisosYTokensDeRecuperacion() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, Role.USER)));

        service.deleteAccount(USER_ID, ADMIN_ID);

        verify(followRepository).purgeByUserId(USER_ID);
        verify(notificationRepository).purgeByUserId(USER_ID);
        verify(tokenRepository).deleteByUserId(USER_ID);
    }

    @Test
    void unAdministradorNoPuedeEliminarSuPropiaCuenta() {
        assertThatThrownBy(() -> service.deleteAccount(ADMIN_ID, ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessage("No puedes eliminar tu propia cuenta.");

        verifyNoInteractions(userRepository, followRepository, notificationRepository, tokenRepository, auditService);
    }

    @Test
    void soloSePuedenEliminarCuentasDeConsumidores() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(account(2L, Role.ADMIN)));

        assertThatThrownBy(() -> service.deleteAccount(2L, ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessage("Solo se pueden eliminar cuentas de consumidores.");

        verify(userRepository, never()).save(any());
        verifyNoInteractions(followRepository, notificationRepository, tokenRepository, auditService);
    }

    @Test
    void unaCuentaYaEliminadaSeTrataComoInexistente() {
        User user = account(USER_ID, Role.USER);
        user.setDeletedAt(OffsetDateTime.now(clock).minusDays(1));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.deleteAccount(USER_ID, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void conUnaCuentaInexistenteResponde404() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteAccount(99L, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);

        verifyNoInteractions(followRepository, notificationRepository, tokenRepository, auditService);
    }
}