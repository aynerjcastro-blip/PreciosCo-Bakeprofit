package com.comprasco.bakeprofit.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


import com.comprasco.bakeprofit.auth.dto.AdminAuditEntryResponse;
import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AdminAuditLog;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.AdminAuditLogRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/**
 * Historial de acciones administrativas sobre cuentas de clientes (HU-44, RN-23 y RF48):
 * registra cada cambio con su fecha y su responsable, y lo consulta.
 */
@Service
public class AdminAuditService {

    /** Tamaño máximo de una página del historial (el mismo límite que el listado de clientes). */
    public static final int MAX_PAGE_SIZE = 50;

    // Más recientes primero; el id desempata para que las páginas no repitan ni salten líneas
    private static final Sort NEWEST_FIRST = Sort.by(
            Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final AdminAuditLogRepository auditRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public AdminAuditService(AdminAuditLogRepository auditRepository, UserRepository userRepository, Clock clock) {
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Registra una acción. Debe llamarse dentro de la transacción del cambio que registra.
     *
     * @param adminId      administrador responsable (viene del token, nunca del cuerpo)
     * @param targetUserId cuenta afectada
     * @param action       qué se hizo
     * @param details      nombres de los campos que cambiaron, sin valores; null si no aplica
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long adminId, Long targetUserId, AdminAction action, String details) {
        auditRepository.save(new AdminAuditLog(adminId, targetUserId, action, details, OffsetDateTime.now(clock)));
    }

    /**
     * Historial de una cuenta de cliente, de lo más reciente a lo más antiguo. Incluye las cuentas
     * eliminadas: su historial termina con la acción DELETE y sigue siendo consultable.
     *
     * @throws ForbiddenActionException si la cuenta no es de un consumidor (403)
     * @throws UserNotFoundException    si la cuenta no existe (404)
     */
    @Transactional(readOnly = true)
    public PagedModel<AdminAuditEntryResponse> history(Long targetUserId, int page, int size) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado con id: " + targetUserId));
        if (target.getRole() != Role.USER) {
            throw new ForbiddenActionException("Solo se puede consultar el historial de cuentas de consumidores.");
        }

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                NEWEST_FIRST);
        Page<AdminAuditLog> found = auditRepository.findByTargetUserId(targetUserId, pageable);

        // Un solo lote para los nombres de los administradores, no una consulta por línea
        Set<Long> adminIds = found.getContent().stream()
                .map(AdminAuditLog::getAdminId)
                .collect(Collectors.toSet());
        Map<Long, String> adminNames = userRepository.findAllById(adminIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return new PagedModel<>(found.map(entry ->
                AdminAuditEntryResponse.from(entry, adminNames.get(entry.getAdminId()))));
    }
}