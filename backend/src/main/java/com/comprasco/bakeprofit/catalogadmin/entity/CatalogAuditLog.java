package com.comprasco.bakeprofit.catalogadmin.entity;

import java.time.OffsetDateTime;

import com.comprasco.bakeprofit.auth.entity.AdminAction;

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
 * Un cambio del administrador sobre una marca, categoría, tienda o producto (HT-26, D5, RN-23).
 * Sin llave foránea a la entidad: el historial de algo eliminado sigue consultable, por eso guarda
 * el nombre que tenía en ese momento. Los registros solo se insertan: nunca se editan ni se borran.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "catalog_audit_log")
public class CatalogAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_id", nullable = false, updatable = false)
    private Long adminId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 20, updatable = false)
    private CatalogEntityType entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private Long entityId;

    @Column(name = "entity_name", nullable = false, length = 255, updatable = false)
    private String entityName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private AdminAction action;

    /** Campos que cambiaron con su valor anterior y el nuevo, o el conteo de una cascada; null si no aplica. */
    @Column(length = 2000, updatable = false)
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public CatalogAuditLog(Long adminId, CatalogEntityType entityType, Long entityId, String entityName,
            AdminAction action, String details, OffsetDateTime createdAt) {
        this.adminId = adminId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.entityName = entityName;
        this.action = action;
        this.details = details;
        this.createdAt = createdAt;
    }
}