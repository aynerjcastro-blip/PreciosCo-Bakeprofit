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

    /** Ids de los seguimientos con el aviso activo: lo que revisa el detector de bajas. */
    @Query("SELECT f.id FROM Follow f WHERE f.notificationActive = true")
    List<Long> findActiveIds();

    /** Ids de los seguimientos con el aviso activo de un producto: lo que revisa el aviso inmediato. */
    @Query("SELECT f.id FROM Follow f WHERE f.notificationActive = true AND f.product.id = :productId")
    List<Long> findActiveIdsByProductId(@Param("productId") Long productId);

        /**
     * Borra todos los seguimientos de un usuario (eliminación de cuenta). Debe ejecutarse dentro de una transacción.
     */
    @Modifying
    @Query("DELETE FROM Follow f WHERE f.user.id = :userId")
    void purgeByUserId(@Param("userId") Long userId);
}