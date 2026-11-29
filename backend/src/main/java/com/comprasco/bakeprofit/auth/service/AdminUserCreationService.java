package com.comprasco.bakeprofit.auth.service;

import java.util.UUID;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.dto.AdminCreateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUserCreatedResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserResponse;
import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.PasswordResetToken;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.EmailAlreadyExistsException;
import com.comprasco.bakeprofit.auth.repository.PasswordResetTokenRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.notification.service.EmailService;

/**
 * Creación de cuentas de clientes por un administrador (HU-44, RF40, decisión 4).
 * <p>
 * El administrador nunca define ni conoce la contraseña: la cuenta nace con una aleatoria que
 * nadie ve y el cliente recibe un enlace para elegir la suya (el mismo flujo de recuperación,
 * HU-25). Siempre se crea un cliente (rol USER).
 */
@Service
public class AdminUserCreationService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserCreationService.class);

    private static final String INVITATION_SUBJECT = "Tu cuenta en PreciosCo";

       private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AdminAuditService auditService;
    private final String frontendUrl;

    public AdminUserCreationService(UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailService emailService,
            AdminAuditService auditService,
            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.auditService = auditService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    /**
     * Crea la cuenta de un cliente y le envía el enlace para elegir su contraseña. Si el correo no
     * puede enviarse, la cuenta se crea igual y {@code emailSent} vale false.
     *
     * @param request datos del cliente
     * @param adminId id del administrador (viene del token, nunca del cuerpo)
     * @throws EmailAlreadyExistsException si ya hay una cuenta con ese correo (409)
     */
    @Transactional
    public AdminUserCreatedResponse create(AdminCreateUserRequest request, Long adminId) {
        String name = request.name().trim();
        String email = request.email().trim();

        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyExistsException(email);
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        // La columna password es not-null; esta contraseña nunca se usa ni se muestra
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(Role.USER);
        user.setActive(true);
        user.setAuthProvider(AuthProvider.LOCAL);

        User saved;
        try {
            saved = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Otra petición creó el mismo correo entre la consulta y el INSERT
            throw new EmailAlreadyExistsException(email);
        }

        PasswordResetToken token = new PasswordResetToken(saved);
        tokenRepository.save(token);

        boolean emailSent = sendInvitation(saved, token);

                auditService.record(adminId, saved.getId(), AdminAction.CREATE, null);
        log.info("Cuenta {} creada por el administrador {} (correo enviado: {})",
                saved.getId(), adminId, emailSent);

        return new AdminUserCreatedResponse(AdminUserResponse.from(saved), emailSent);
    }

    private boolean sendInvitation(User user, PasswordResetToken token) {
        String link = frontendUrl + "/reset-password?token=" + token.getToken();
        String body = "Hola " + user.getName() + ",\n\n"
                + "Un administrador creó una cuenta para ti en PreciosCo. "
                + "Para elegir tu contraseña y entrar, usa este enlace (vale 30 minutos):\n\n"
                + link + "\n\n"
                + "Si el enlace vence, usa «¿Olvidaste tu contraseña?» con este correo para recibir uno nuevo.\n"
                + "Si no esperabas este mensaje, puedes ignorarlo.";
        try {
            emailService.sendEmail(user.getEmail(), INVITATION_SUBJECT, body);
            return true;
        } catch (MailException e) {
            // La cuenta ya existe; el administrador lo sabe por emailSent = false
            log.error("No se pudo enviar el correo de bienvenida a la cuenta {}", user.getId(), e);
            return false;
        }
    }
}