package com.comprasco.bakeprofit.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.PasswordResetTokenRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;
import com.comprasco.bakeprofit.notification.repository.NotificationRepository;

/**
 * Eliminación de cuentas de consumidores por un administrador (HU-44, RF40; política DP-54, opción B).
 * <p>
 * La cuenta <b>no se borra</b>: se anonimiza. Así se conservan los registros que no identifican a nadie
 * (pagos, suscripciones, calificaciones y reportes) y las claves foráneas siguen válidas.
 * <ul>
 *   <li>Se pierden los datos personales: nombre, correo y contraseña.</li>
 *   <li>Se borran los seguimientos, los avisos y los tokens de recuperación, que no tienen valor sin la persona.</li>
 *   <li>Queda registrado quién la eliminó y cuándo (RN-23), en la cuenta y en el historial administrativo.</li>
 *   <li>El correo original queda libre: la persona puede registrarse de nuevo con una cuenta nueva.</li>
 * </ul>
 * La operación es irreversible.
 */
@Service
public class AccountDeletionService {

    static final String DELETED_NAME = "Cuenta eliminada";
    static final String DELETED_EMAIL_PREFIX = "eliminada-";
    // .invalid está reservado (RFC 2606): nunca resuelve a un buzón real
    static final String DELETED_EMAIL_DOMAIN = "@preciosco.invalid";

    private final UserRepository userRepository;
    private final FollowRepository followRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminAuditService auditService;
    private final Clock clock;

    public AccountDeletionService(
            UserRepository userRepository,
            FollowRepository followRepository,
            NotificationRepository notificationRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            AdminAuditService auditService,
            Clock clock) {
        this.userRepository = userRepository;
        this.followRepository = followRepository;
        this.notificationRepository = notificationRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
    }

    /**
     * Elimina (anonimiza) la cuenta de un consumidor.
     *
     * @param targetId id de la cuenta a eliminar
     * @param adminId  id del administrador que la elimina (viene del token, nunca del cuerpo)
     * @throws ForbiddenActionException si el administrador intenta eliminarse a sí mismo o la cuenta no es de un consumidor (403)
     * @throws UserNotFoundException    si la cuenta no existe o ya fue eliminada (404)
     */
    @Transactional
    public void deleteAccount(Long targetId, Long adminId) {
        if (targetId.equals(adminId)) {
            throw new ForbiddenActionException("No puedes eliminar tu propia cuenta.");
        }

        User user = userRepository.findById(targetId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado con id: " + targetId));

        if (user.getRole() != Role.USER) {
            throw new ForbiddenActionException("Solo se pueden eliminar cuentas de consumidores.");
        }

        // Datos de uso sin valor sin la persona
        followRepository.purgeByUserId(targetId);
        notificationRepository.purgeByUserId(targetId);
        tokenRepository.deleteByUserId(targetId);

        // Anonimización: el correo lleva el id para seguir siendo único; la contraseña se vuelve irrecuperable
        user.setName(DELETED_NAME);
        user.setEmail(DELETED_EMAIL_PREFIX + user.getId() + DELETED_EMAIL_DOMAIN);
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setActive(false);
        user.setFailedAttempts(0);
        user.setLockTime(null);
        user.setDeletedAt(OffsetDateTime.now(clock));
        user.setDeletedBy(adminId);

        userRepository.save(user);
        auditService.record(adminId, targetId, AdminAction.DELETE, null);
    }
}