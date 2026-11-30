package com.comprasco.bakeprofit.follow.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import com.comprasco.bakeprofit.follow.entity.Follow;

public interface FollowRepository extends JpaRepository<Follow, Long> {

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    Optional<Follow> findByIdAndUserId(Long id, Long userId);

    Optional<Follow> findByUserIdAndProductId(Long userId, Long productId);

    List<Follow> findByUserIdOrderByRegistrationDateDesc(Long userId);

    long countByUserIdAndBlockedByPlanFalse(Long userId);

    @Modifying
    @Query("UPDATE Follow f SET f.blockedByPlan = false WHERE f.user.id = :userId AND f.blockedByPlan = true")
    void unblockForPremium(@Param("userId") Long userId);

    @Modifying
    @Query(value = """
        WITH ranked AS (
            SELECT id, row_number() OVER (ORDER BY registration_date DESC, id DESC) > :maxActive AS blocked
            FROM follows WHERE user_id = :userId
        )
        UPDATE follows f SET blocked_by_plan = ranked.blocked
        FROM ranked WHERE f.id = ranked.id AND f.blocked_by_plan <> ranked.blocked
        """, nativeQuery = true)
    void applyFreeLimit(@Param("userId") Long userId, @Param("maxActive") int maxActive);

    /** Ids de los seguimientos con el aviso activo: lo que revisa el detector de bajas. */
    @Query("SELECT f.id FROM Follow f WHERE f.notificationActive = true AND f.blockedByPlan = false")
    List<Long> findActiveIds();

    /** Ids de los seguimientos con el aviso activo de un producto: lo que revisa el aviso inmediato. */
    @Query("SELECT f.id FROM Follow f WHERE f.notificationActive = true AND f.blockedByPlan = false AND f.product.id = :productId")
    List<Long> findActiveIdsByProductId(@Param("productId") Long productId);

        /**
     * Borra todos los seguimientos de un usuario (eliminación de cuenta). Debe ejecutarse dentro de una transacción.
     */
    @Modifying
    @Query("DELETE FROM Follow f WHERE f.user.id = :userId")
    void purgeByUserId(@Param("userId") Long userId);
}