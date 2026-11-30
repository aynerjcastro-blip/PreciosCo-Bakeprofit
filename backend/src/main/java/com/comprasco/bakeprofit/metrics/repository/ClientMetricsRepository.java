package com.comprasco.bakeprofit.metrics.repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.comprasco.bakeprofit.auth.entity.User;

/**
 * Consultas de las métricas de clientes activos (HU-45). Solo cuentan clientes: rol USER, activos y no
 * eliminados. Es SQL nativo porque agrupa por periodos con {@code date_trunc}.
 */
public interface ClientMetricsRepository extends Repository<User, Long> {

    /** Una fila de resultado: el inicio del periodo (texto yyyy-MM-dd) y cuántos clientes. */
    interface Row {
        String getBucket();

        Long getClients();
    }

    /** Clientes con actividad en cada día del rango (ambos extremos incluidos). */
    @Query(value = """
            SELECT CAST(a.activity_date AS text) AS bucket, COUNT(*) AS clients
            FROM user_activity_daily a
            JOIN users u ON u.id = a.user_id
            WHERE a.activity_date BETWEEN CAST(:from AS date) AND CAST(:to AS date)
              AND u.role = 'USER' AND u.active AND u.deleted_at IS NULL
            GROUP BY a.activity_date
            ORDER BY a.activity_date
            """, nativeQuery = true)
    List<Row> findDailyActive(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * Clientes distintos con actividad en cada periodo ({@code week} o {@code month}); el inicio del
     * periodo viene como texto yyyy-MM-dd (lunes en semanas, día 1 en meses).
     */
    @Query(value = """
            SELECT CAST(CAST(date_trunc(CAST(:unit AS text), CAST(a.activity_date AS timestamp)) AS date) AS text)
                       AS bucket,
                   COUNT(DISTINCT a.user_id) AS clients
            FROM user_activity_daily a
            JOIN users u ON u.id = a.user_id
            WHERE a.activity_date BETWEEN CAST(:from AS date) AND CAST(:to AS date)
              AND u.role = 'USER' AND u.active AND u.deleted_at IS NULL
            GROUP BY 1
            ORDER BY 1
            """, nativeQuery = true)
    List<Row> findDistinctActive(@Param("unit") String unit, @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /** Clientes con actividad desde {@code since} («en línea ahora»). */
    @Query(value = """
            SELECT COUNT(*) FROM users u
            WHERE u.role = 'USER' AND u.active AND u.deleted_at IS NULL
              AND u.last_active_at >= :since
            """, nativeQuery = true)
    long countOnlineSince(@Param("since") OffsetDateTime since);
}