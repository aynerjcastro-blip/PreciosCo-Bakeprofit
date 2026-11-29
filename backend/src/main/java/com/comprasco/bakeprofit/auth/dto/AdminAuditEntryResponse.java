package com.comprasco.bakeprofit.auth.dto;

import java.time.OffsetDateTime;

import com.comprasco.bakeprofit.auth.entity.AdminAction;
import com.comprasco.bakeprofit.auth.entity.AdminAuditLog;

/** Una línea del historial de una cuenta: qué administrador hizo qué y cuándo (RF48). */
public record AdminAuditEntryResponse(
        Long id,
        Long adminId,
        String adminName,
        AdminAction action,
        String details,
        OffsetDateTime createdAt) {

    public static AdminAuditEntryResponse from(AdminAuditLog entry, String adminName) {
        return new AdminAuditEntryResponse(
                entry.getId(),
                entry.getAdminId(),
                adminName,
                entry.getAction(),
                entry.getDetails(),
                entry.getCreatedAt());
    }
}