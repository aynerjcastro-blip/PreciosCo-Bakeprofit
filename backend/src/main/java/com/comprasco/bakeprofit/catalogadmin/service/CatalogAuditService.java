package com.comprasco.bakeprofit.catalogadmin.service;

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

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.auth.security.SecurityUtils;
import com.comprasco.bakeprofit.catalogadmin.dto.CatalogAuditEntryResponse;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogAuditLog;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;
import com.comprasco.bakeprofit.catalogadmin.repository.CatalogAuditLogRepository;

/**
 * Historial de cambios del catálogo (HT-26, D5, RN-23): registra cada cambio con su fecha y su
 * responsable, y lo consulta. El responsable sale del token (nunca del cuerpo) y la línea se anota
 * dentro de la misma transacción del cambio: si el cambio falla, no queda historial de algo que no pasó.
 */
@Service
public class CatalogAuditService {

    /** Tamaño máximo de una página del historial (el mismo límite que los listados del panel). */
    public static final int MAX_PAGE_SIZE = 50;

    private static final int NAME_MAX_LENGTH = 255;

    // Más recientes primero; el id desempata para que las páginas no repitan ni salten líneas
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final CatalogAuditLogRepository auditRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public CatalogAuditService(CatalogAuditLogRepository auditRepository, UserRepository userRepository,
            Clock clock) {
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Registra un cambio. Debe llamarse dentro de la transacción del cambio que registra.
     *
     * @param entityName nombre que tenía la entidad en ese momento (el historial de algo eliminado lo conserva)
     * @param details    campos que cambiaron con valor anterior y nuevo, o el conteo de una cascada; null si no aplica
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(CatalogEntityType entityType, Long entityId, String entityName, AdminAction action,
            String details) {
        Long adminId = SecurityUtils.getCurrentUser().getId();
        auditRepository.save(new CatalogAuditLog(adminId, entityType, entityId, truncate(entityName),
                action, details, OffsetDateTime.now(clock)));
    }

    /**
     * Historial de una entidad, de lo más reciente a lo más antiguo. No exige que la entidad exista:
     * una eliminada conserva su historial, que termina con la acción DELETE. Un id sin cambios
     * registrados devuelve una página vacía.
     */
    @Transactional(readOnly = true)
    public PagedModel<CatalogAuditEntryResponse> history(CatalogEntityType entityType, Long entityId,
            int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                NEWEST_FIRST);
        Page<CatalogAuditLog> found = auditRepository.findByEntityTypeAndEntityId(entityType, entityId, pageable);

        // Un solo lote para los nombres de los administradores, no una consulta por línea
        Set<Long> adminIds = found.getContent().stream()
                .map(CatalogAuditLog::getAdminId)
                .collect(Collectors.toSet());
        Map<Long, String> adminNames = userRepository.findAllById(adminIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName));

        return new PagedModel<>(found.map(entry ->
                CatalogAuditEntryResponse.from(entry, adminNames.get(entry.getAdminId()))));
    }

    private static String truncate(String name) {
        return name.length() <= NAME_MAX_LENGTH ? name : name.substring(0, NAME_MAX_LENGTH);
    }
}