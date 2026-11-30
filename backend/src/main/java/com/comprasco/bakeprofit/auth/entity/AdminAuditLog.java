package com.comprasco.bakeprofit.auth.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Una acción de un administrador sobre la cuenta de un cliente (HU-44, RN-23 y RF48).
 * Los registros solo se insertan: nunca se editan ni se borran.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "admin_audit_log")
public class AdminAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_id", nullable = false, updatable = false)
    private Long adminId;

    @Column(name = "target_user_id", nullable = false, updatable = false)
    private Long targetUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private AdminAction action;

    /** Nombres de los campos que cambiaron, sin sus valores; null si la acción no tiene detalle. */
    @Column(length = 255, updatable = false)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public AdminAuditLog(Long adminId, Long targetUserId, AdminAction action, String details,
            OffsetDateTime createdAt) {
        this.adminId = adminId;
        this.targetUserId = targetUserId;
        this.action = action;
        this.details = details;
        this.createdAt = createdAt;
    }
}