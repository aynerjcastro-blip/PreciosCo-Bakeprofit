package com.comprasco.bakeprofit.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.dto.AdminUpdateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUserResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserSearchCriteria;
import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.EmailAlreadyExistsException;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.auth.repository.UserSpecifications;

/**
 * Gestión de cuentas de consumidores por un administrador (HU-44, RF40, RF47 y RF48).
 * <p>
 * Decisión 2: «desactivar» y «bloquear» son una sola acción ({@code active = false}).
 * El bloqueo temporal por intentos fallidos es otro mecanismo, automático, y no se mezcla aquí.
 * <p>
 * Decisión 3: un «cliente» es una cuenta USER no eliminada. Las cuentas ADMIN, SUPPLIER y
 * las anonimizadas no se listan ni se gestionan.
 * <p>
 * Decisión 5: cada cambio queda en el historial (fecha y responsable) dentro de su misma transacción.
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    /** Tamaño máximo de una página del listado (el mismo límite que la búsqueda de productos). */
    public static final int MAX_PAGE_SIZE = 50;

    // Más recientes primero; el id desempata para que las páginas no repitan ni salten cuentas
    private static final Sort NEWEST_FIRST = Sort.by(
            Sort.Order.desc("registrationDate"), Sort.Order.desc("id"));

    private final UserRepository userRepository;
    private final AdminAuditService auditService;

    public AdminUserService(UserRepository userRepository, AdminAuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    /**
     * Lista los clientes con los filtros indicados. Una página fuera de rango da una lista vacía;
     * un tamaño fuera de rango se ajusta entre 1 y {@link #MAX_PAGE_SIZE}.
     */
    @Transactional(readOnly = true)
    public PagedModel<AdminUserResponse> search(AdminUserSearchCriteria criteria, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                NEWEST_FIRST);

        Page<User> found = userRepository.findAll(UserSpecifications.consumers(criteria), pageable);
        return new PagedModel<>(found.map(AdminUserResponse::from));
    }

    /**
     * Consulta un cliente.
     *
     * @throws ForbiddenActionException si la cuenta no es de un consumidor (403)
     * @throws UserNotFoundException    si la cuenta no existe o fue eliminada (404)
     */
    @Transactional(readOnly = true)
    public AdminUserResponse findById(Long targetId) {
        return AdminUserResponse.from(findConsumer(targetId));
    }

    /**
     * Edita el nombre y el correo de un cliente. Si no cambia nada, no guarda ni registra historial.
     * <p>
     * Si cambia el correo, la sesión abierta del cliente deja de servir (su token usa el correo como
     * identificador) y debe iniciar sesión de nuevo con el correo nuevo.
     *
     * @param targetId id de la cuenta a editar
     * @param request  nombre y correo nuevos
     * @param adminId  id del administrador (viene del token, nunca del cuerpo)
     * @throws ForbiddenActionException    si la cuenta no es de un consumidor, o es de Google y se intenta cambiar el correo (403)
     * @throws UserNotFoundException       si la cuenta no existe o fue eliminada (404)
     * @throws EmailAlreadyExistsException si el correo ya pertenece a otra cuenta (409)
     */
    @Transactional
    public AdminUserResponse update(Long targetId, AdminUpdateUserRequest request, Long adminId) {
        User user = findConsumer(targetId);

        String newName = request.name().trim();
        String newEmail = request.email().trim();
        boolean nameChanged = !newName.equals(user.getName());
        boolean emailChanged = !newEmail.equals(user.getEmail());

        if (!nameChanged && !emailChanged) {
            return AdminUserResponse.from(user);
        }

        if (emailChanged) {
            // Google identifica la cuenta por correo; cambiarlo rompería su inicio de sesión (DP-23)
            if (user.getAuthProvider() == AuthProvider.GOOGLE) {
                throw new ForbiddenActionException(
                        "Las cuentas creadas con Google no pueden cambiar su correo.");
            }

            boolean takenByAnother = userRepository.findByEmail(newEmail)
                    .filter(other -> !other.getId().equals(user.getId()))
                    .isPresent();
            if (takenByAnother) {
                throw new EmailAlreadyExistsException(newEmail);
            }
        }

        user.setName(newName);
        user.setEmail(newEmail);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Otra petición tomó ese correo entre la consulta y el UPDATE
            throw new EmailAlreadyExistsException(newEmail);
        }

        // En el historial van los nombres de los campos, nunca sus valores
        auditService.record(adminId, targetId, AdminAction.UPDATE, changedFields(nameChanged, emailChanged));
        log.info("Cuenta {} editada por el administrador {}", targetId, adminId);
        return AdminUserResponse.from(user);
    }

    /**
     * Desactiva la cuenta de un consumidor. Su token deja de servir en la siguiente petición,
     * porque {@code JwtAuthFilter} revisa {@code active} en cada una. Si ya estaba inactiva no hace nada.
     *
     * @param targetId id de la cuenta a desactivar
     * @param adminId  id del administrador (viene del token, nunca del cuerpo)
     * @throws ForbiddenActionException si el administrador intenta desactivarse a sí mismo o la cuenta no es de un consumidor (403)
     * @throws UserNotFoundException    si la cuenta no existe o fue eliminada (404)
     */
    @Transactional
    public void deactivate(Long targetId, Long adminId) {
        if (targetId.equals(adminId)) {
            throw new ForbiddenActionException("No puedes desactivar tu propia cuenta.");
        }

        User user = findConsumer(targetId);
        if (!Boolean.TRUE.equals(user.getActive())) {
            return;
        }

        user.setActive(false);
        userRepository.save(user);
        auditService.record(adminId, targetId, AdminAction.DEACTIVATE, null);
        log.info("Cuenta {} desactivada por el administrador {}", targetId, adminId);
    }

    /**
     * Reactiva la cuenta de un consumidor y limpia el bloqueo temporal por intentos fallidos,
     * para que pueda iniciar sesión de inmediato. Si ya estaba activa y sin bloqueo no hace nada.
     *
     * @param targetId id de la cuenta a activar
     * @param adminId  id del administrador (viene del token, nunca del cuerpo)
     * @throws ForbiddenActionException si la cuenta no es de un consumidor (403)
     * @throws UserNotFoundException    si la cuenta no existe o fue eliminada (404)
     */
    @Transactional
    public void activate(Long targetId, Long adminId) {
        User user = findConsumer(targetId);

        boolean wasInactive = !Boolean.TRUE.equals(user.getActive());
        boolean wasLocked = user.getLockTime() != null
                || (user.getFailedAttempts() != null && user.getFailedAttempts() > 0);
        if (!wasInactive && !wasLocked) {
            return;
        }

        user.setActive(true);
        user.setFailedAttempts(0);
        user.setLockTime(null);
        userRepository.save(user);
        auditService.record(adminId, targetId, AdminAction.ACTIVATE, null);
        log.info("Cuenta {} activada por el administrador {}", targetId, adminId);
    }

    private static String changedFields(boolean nameChanged, boolean emailChanged) {
        if (nameChanged && emailChanged) {
            return "name,email";
        }
        return nameChanged ? "name" : "email";
    }

    /**
     * Busca una cuenta gestionable: existe, no fue eliminada y es de un consumidor.
     * Una cuenta eliminada se trata como inexistente; así nunca se reactiva una anonimizada
     * (la base también lo impide con {@code chk_users_deleted_inactive}).
     */
    private User findConsumer(Long targetId) {
        User user = userRepository.findById(targetId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado con id: " + targetId));

        if (user.getRole() != Role.USER) {
            throw new ForbiddenActionException("Solo se pueden gestionar cuentas de consumidores.");
        }
        return user;
    }
}