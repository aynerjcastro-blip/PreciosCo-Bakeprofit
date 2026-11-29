package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
import org.springframework.dao.DataIntegrityViolationException;

import com.comprasco.bakeprofit.auth.dto.AdminUpdateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUserResponse;
import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.EmailAlreadyExistsException;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Edición de clientes por un administrador (HU-44, RF40). */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceUpdateTest {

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

    private User account(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setName("Ana Pérez");
        user.setEmail("ana@correo.com");
        user.setRole(role);
        user.setActive(true);
        user.setPlan(Plan.FREE);
        user.setAuthProvider(AuthProvider.LOCAL);
        user.setRegistrationDate(LocalDateTime.of(2026, 11, 1, 9, 0));
        return user;
    }

    @Test
    void cambiaNombreYCorreoYRegistraLosCamposCambiados() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("nuevo@correo.com")).thenReturn(Optional.empty());

        AdminUserResponse response = service.update(USER_ID,
                new AdminUpdateUserRequest("  Ana María ", " nuevo@correo.com "), ADMIN_ID);

        assertThat(user.getName()).isEqualTo("Ana María");
        assertThat(user.getEmail()).isEqualTo("nuevo@correo.com");
        assertThat(response.name()).isEqualTo("Ana María");
        assertThat(response.email()).isEqualTo("nuevo@correo.com");
        verify(userRepository).saveAndFlush(user);
        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.UPDATE, "name,email");
    }

    @Test
    void siSoloCambiaElNombreNoRevisaElCorreo() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.update(USER_ID, new AdminUpdateUserRequest("Ana María", "ana@correo.com"), ADMIN_ID);

        assertThat(user.getName()).isEqualTo("Ana María");
        verify(userRepository, never()).findByEmail(anyString());
        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.UPDATE, "name");
    }

    @Test
    void siSoloCambiaElCorreoElHistorialDiceEmail() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("nuevo@correo.com")).thenReturn(Optional.empty());

        service.update(USER_ID, new AdminUpdateUserRequest("Ana Pérez", "nuevo@correo.com"), ADMIN_ID);

        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.UPDATE, "email");
    }

    @Test
    void sinCambiosNoGuardaNiRegistraHistorial() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        AdminUserResponse response = service.update(USER_ID,
                new AdminUpdateUserRequest("  Ana Pérez ", " ana@correo.com"), ADMIN_ID);

        assertThat(response.email()).isEqualTo("ana@correo.com");
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void unCorreoDeOtraCuentaResponde409() {
        User user = account(USER_ID, Role.USER);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("otro@correo.com")).thenReturn(Optional.of(account(9L, Role.USER)));

        assertThatThrownBy(() -> service.update(USER_ID,
                new AdminUpdateUserRequest("Ana Pérez", "otro@correo.com"), ADMIN_ID))
                .isInstanceOf(EmailAlreadyExistsException.class);

        assertThat(user.getEmail()).isEqualTo("ana@correo.com");
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void siOtraPeticionTomaElCorreoAlMismoTiempoResponde409() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, Role.USER)));
        when(userRepository.findByEmail("nuevo@correo.com")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("users_email_key"));

        assertThatThrownBy(() -> service.update(USER_ID,
                new AdminUpdateUserRequest("Ana Pérez", "nuevo@correo.com"), ADMIN_ID))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verifyNoInteractions(auditService);
    }

    @Test
    void unaCuentaDeGoogleNoPuedeCambiarDeCorreo() {
        User user = account(USER_ID, Role.USER);
        user.setAuthProvider(AuthProvider.GOOGLE);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.update(USER_ID,
                new AdminUpdateUserRequest("Ana Pérez", "nuevo@correo.com"), ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class);

        assertThat(user.getEmail()).isEqualTo("ana@correo.com");
        verify(userRepository, never()).findByEmail(anyString());
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void unaCuentaDeGoogleSiPuedeCambiarDeNombre() {
        User user = account(USER_ID, Role.USER);
        user.setAuthProvider(AuthProvider.GOOGLE);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        service.update(USER_ID, new AdminUpdateUserRequest("Ana María", "ana@correo.com"), ADMIN_ID);

        assertThat(user.getName()).isEqualTo("Ana María");
        verify(auditService).record(ADMIN_ID, USER_ID, AdminAction.UPDATE, "name");
    }

    @Test
    void unaCuentaInexistenteOEliminadaResponde404() {
        User deleted = account(USER_ID, Role.USER);
        deleted.setDeletedAt(OffsetDateTime.parse("2026-11-23T10:00:00Z"));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(deleted));
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        AdminUpdateUserRequest request = new AdminUpdateUserRequest("Ana María", "ana@correo.com");

        assertThatThrownBy(() -> service.update(USER_ID, request, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.update(99L, request, ADMIN_ID))
                .isInstanceOf(UserNotFoundException.class);

        verifyNoInteractions(auditService);
    }

    @Test
    void unaCuentaQueNoEsDeConsumidorResponde403() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(account(2L, Role.ADMIN)));

        assertThatThrownBy(() -> service.update(2L,
                new AdminUpdateUserRequest("Otro Nombre", "ana@correo.com"), ADMIN_ID))
                .isInstanceOf(ForbiddenActionException.class);

        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }
}