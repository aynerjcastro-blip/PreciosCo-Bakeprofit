package com.comprasco.bakeprofit.catalogadmin.dto;

import java.time.OffsetDateTime;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogAuditLog;
import com.comprasco.bakeprofit.catalogadmin.entity.CatalogEntityType;

/** Una línea del historial del catálogo: qué administrador hizo qué y cuándo (HT-26, D5, RN-23). */
public record CatalogAuditEntryResponse(
        Long id,
        Long adminId,
        String adminName,
        CatalogEntityType entityType,
        Long entityId,
        String entityName,
        AdminAction action,
        String details,
        OffsetDateTime createdAt) {

    public static CatalogAuditEntryResponse from(CatalogAuditLog entry, String adminName) {
        return new CatalogAuditEntryResponse(
                entry.getId(),
                entry.getAdminId(),
                adminName,
                entry.getEntityType(),
                entry.getEntityId(),
                entry.getEntityName(),
                entry.getAction(),
                entry.getDetails(),
                entry.getCreatedAt());
    }
}