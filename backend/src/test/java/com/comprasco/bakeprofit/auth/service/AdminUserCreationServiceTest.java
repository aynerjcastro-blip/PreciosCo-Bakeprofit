package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.comprasco.bakeprofit.auth.dto.AdminCreateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUserCreatedResponse;
import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.PasswordResetToken;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.EmailAlreadyExistsException;
import com.comprasco.bakeprofit.auth.repository.PasswordResetTokenRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.notification.service.EmailService;

/** Creación de clientes por un administrador (HU-44, decisión 4). */
@ExtendWith(MockitoExtension.class)
class AdminUserCreationServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final String FRONTEND_URL = "https://preciosco.app";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetTokenRepository tokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private EmailService emailService;
    @Mock
    private AdminAuditService auditService;

    private AdminUserCreationService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserCreationService(
                userRepository, tokenRepository, passwordEncoder, emailService, auditService, FRONTEND_URL);
    }

    private AdminCreateUserRequest request() {
        return new AdminCreateUserRequest("  Ana Pérez ", " ana@correo.com ");
    }

    /** Simula el INSERT: la base asigna el id y devuelve la misma cuenta. */
    private void givenTheEmailIsFree() {
        when(userRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hash-aleatorio");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(7L);
            return user;
        });
    }

    @Test
    void creaUnClienteActivoConContrasenaAleatoriaCodificada() {
        givenTheEmailIsFree();

        AdminUserCreatedResponse created = service.create(request(), ADMIN_ID);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(saved.capture());
        User user = saved.getValue();
        assertThat(user.getName()).isEqualTo("Ana Pérez");
        assertThat(user.getEmail()).isEqualTo("ana@correo.com");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getActive()).isTrue();
        assertThat(user.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
        assertThat(user.getPassword()).isEqualTo("hash-aleatorio");

        assertThat(created.user().id()).isEqualTo(7L);
        assertThat(created.user().email()).isEqualTo("ana@correo.com");
        assertThat(created.emailSent()).isTrue();
        verify(auditService).record(ADMIN_ID, 7L, AdminAction.CREATE, null);
    }

    @Test
    void guardaElTokenYEnviaElEnlaceAlCliente() {
        givenTheEmailIsFree();

        service.create(request(), ADMIN_ID);

        ArgumentCaptor<PasswordResetToken> token = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(token.capture());
        assertThat(token.getValue().getUser().getId()).isEqualTo(7L);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(eq("ana@correo.com"), eq("Tu cuenta en PreciosCo"), body.capture());
        assertThat(body.getValue())
                .contains(FRONTEND_URL + "/reset-password?token=" + token.getValue().getToken());
    }

    @Test
    void siElCorreoFallaLaCuentaSeCreaIgualYSeAvisa() {
        givenTheEmailIsFree();
        doThrow(new MailSendException("sin conexión"))
                .when(emailService).sendEmail(anyString(), anyString(), anyString());

        AdminUserCreatedResponse created = service.create(request(), ADMIN_ID);

        assertThat(created.emailSent()).isFalse();
        assertThat(created.user().id()).isEqualTo(7L);
        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(auditService).record(ADMIN_ID, 7L, AdminAction.CREATE, null);
    }

    @Test
    void unaDireccionRepetidaResponde409SinCrearNada() {
        when(userRepository.findByEmail("ana@correo.com")).thenReturn(Optional.of(new User()));

        assertThatThrownBy(() -> service.create(request(), ADMIN_ID))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(tokenRepository, emailService, auditService);
    }

    @Test
    void siOtraPeticionCreaElMismoCorreoAlMismoTiempoResponde409() {
        when(userRepository.findByEmail("ana@correo.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hash-aleatorio");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("users_email_key"));

        assertThatThrownBy(() -> service.create(request(), ADMIN_ID))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verifyNoInteractions(tokenRepository, emailService, auditService);
    }

    @Test
    void laUrlDelFrontendConBarraFinalNoDuplicaLaBarra() {
        service = new AdminUserCreationService(
                userRepository, tokenRepository, passwordEncoder, emailService, auditService, FRONTEND_URL + "/");
        givenTheEmailIsFree();

        service.create(request(), ADMIN_ID);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendEmail(anyString(), anyString(), body.capture());
        assertThat(body.getValue()).contains(FRONTEND_URL + "/reset-password?token=");
        assertThat(body.getValue()).doesNotContain("//reset-password");
    }
}