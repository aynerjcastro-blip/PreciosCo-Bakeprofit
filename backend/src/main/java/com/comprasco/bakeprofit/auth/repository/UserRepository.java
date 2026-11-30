package com.comprasco.bakeprofit.auth.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;

import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

        Optional<User> findByEmail(String email);

        Optional<User> findByEmailAndActiveTrue(String email);

        List<User> findByActiveTrue();

        List<User> findByActiveFalse();

        List<User> findByRole(Role role);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT u FROM User u WHERE u.id = :userId")
        Optional<User> findByIdForUpdate(@Param("userId") Long userId);

        @Query(value = "SELECT plan FROM users WHERE id = :userId FOR UPDATE", nativeQuery = true)
        Optional<String> lockAndReadPlan(@Param("userId") Long userId);

        @Modifying
        @Query("UPDATE User u SET u.plan = :plan WHERE u.id = :userId")
        int updatePlan(@Param("userId") Long userId, @Param("plan") Plan plan);

        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = """
                        UPDATE users
                        SET ai_queries_used = 0,
                            ai_recipes_used = 0,
                            ai_queries_reset_at = ai_queries_reset_at + INTERVAL '1 month'
                        WHERE ai_queries_reset_at <= :now
                        """, nativeQuery = true)
        int resetDueAiQuotas(@Param("now") OffsetDateTime now);

        /**
         * Incrementa en 1 el contador de consultas IA del usuario.
         * Se usa después de cada consulta exitosa al chat de IA.
         */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = """
                        UPDATE users
                        SET ai_queries_used = ai_queries_used + 1
                        WHERE id = :userId
                        """, nativeQuery = true)
        int incrementAiQueriesUsed(@Param("userId") Long userId);

        /**
         * Consume una consulta IA solo si el usuario no ha llegado al límite.
         * Es atómico: dos peticiones concurrentes no pueden pasarse del límite.
         *
         * @return 1 si se consumió, 0 si la cuota estaba agotada
         */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = """
                        UPDATE users
                        SET ai_queries_used = ai_queries_used + 1
                        WHERE id = :userId AND ai_queries_used < :limit
                        """, nativeQuery = true)
        int tryConsumeAiQuery(@Param("userId") Long userId, @Param("limit") int limit);

        /** Devuelve una consulta IA (cuando la llamada a la IA falló). */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = """
                        UPDATE users
                        SET ai_queries_used = GREATEST(ai_queries_used - 1, 0)
                        WHERE id = :userId
                        """, nativeQuery = true)
        int refundAiQuery(@Param("userId") Long userId);

        // ── Recetas (SCRUM-325): contador propio, mismas reglas que las consultas ──

        /** Incrementa en 1 el contador de recetas (PREMIUM, sin límite). */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = "UPDATE users SET ai_recipes_used = ai_recipes_used + 1 WHERE id = :userId", nativeQuery = true)
        int incrementAiRecipesUsed(@Param("userId") Long userId);

        /**
         * Consume una receta solo si el usuario no ha llegado al límite (atómico).
         *
         * @return 1 si se consumió, 0 si la cuota de recetas estaba agotada
         */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = """
                        UPDATE users
                        SET ai_recipes_used = ai_recipes_used + 1
                        WHERE id = :userId AND ai_recipes_used < :limit
                        """, nativeQuery = true)
        int tryConsumeAiRecipe(@Param("userId") Long userId, @Param("limit") int limit);

        /** Devuelve una receta (cuando la IA no pudo responder). */
        @Transactional
        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query(value = "UPDATE users SET ai_recipes_used = GREATEST(ai_recipes_used - 1, 0) WHERE id = :userId", nativeQuery = true)
        int refundAiRecipe(@Param("userId") Long userId);

        /** Lee el contador actual de recetas directamente de la BD. */
        @Query(value = "SELECT ai_recipes_used FROM users WHERE id = :userId", nativeQuery = true)
        int findAiRecipesUsedById(@Param("userId") Long userId);

        /** Lee el contador actual de consultas IA directamente de la BD. */
        @Query(value = "SELECT ai_queries_used FROM users WHERE id = :userId", nativeQuery = true)
        int findAiQueriesUsedById(@Param("userId") Long userId);

        /**
         * Marca la última actividad del cliente (HU-45). No usa clearAutomatically: se llama desde el filtro
         * JWT, donde no hay contexto de persistencia que limpiar.
         */
        @Transactional
        @Modifying
        @Query(value = "UPDATE users SET last_active_at = :now WHERE id = :userId", nativeQuery = true)
        int markActive(@Param("userId") Long userId, @Param("now") OffsetDateTime now);

}