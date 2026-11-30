package com.comprasco.bakeprofit.auth.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.UserActivityDaily;
import com.comprasco.bakeprofit.auth.entity.UserActivityDailyId;

public interface UserActivityDailyRepository extends JpaRepository<UserActivityDaily, UserActivityDailyId> {

    /** Registra la actividad del día. Idempotente: si la fila ya existe, no hace nada. */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO user_activity_daily (user_id, activity_date)
            VALUES (:userId, :day)
            ON CONFLICT (user_id, activity_date) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId, @Param("day") LocalDate day);
}