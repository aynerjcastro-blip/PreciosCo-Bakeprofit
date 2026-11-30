package com.comprasco.bakeprofit.auth.entity;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private LocalDateTime registrationDate = LocalDateTime.now();

    @Column(name = "failed_attempts", nullable = false)
    private Integer failedAttempts = 0;

    @Column(name = "lock_time")
    private LocalDateTime lockTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false)
    private AuthProvider authProvider = AuthProvider.LOCAL;

    @Generated
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "plan", nullable = false, length = 10)
    private Plan plan;

    @Generated
    @Column(name = "ai_queries_used", nullable = false)
    private Integer aiQueriesUsed;

    @Generated
    @Column(name = "ai_queries_reset_at", nullable = false)
    private OffsetDateTime aiQueriesResetAt;

    /** Fecha en que un administrador eliminó (anonimizó) la cuenta; null mientras la cuenta existe (DP-54, opción B). */
    @Column(name = "deleted_at")
    private OffsetDateTime deletedAt;

    /** Id del administrador que eliminó la cuenta. */
    @Column(name = "deleted_by")
    private Long deletedBy;

    /** Recetas pedidas al asistente este mes (SCRUM-325); se reinicia con ai_queries_used. */
    @Generated
    @Column(name = "ai_recipes_used", nullable = false)
    private Integer aiRecipesUsed;

    
    /**
     * Última petición autenticada del cliente (HU-45). Solo la escribe UserActivityService con una
     * consulta propia, por eso no se inserta ni se actualiza desde la entidad.
     */
    @Column(name = "last_active_at", insertable = false, updatable = false)
    private OffsetDateTime lastActiveAt;


}