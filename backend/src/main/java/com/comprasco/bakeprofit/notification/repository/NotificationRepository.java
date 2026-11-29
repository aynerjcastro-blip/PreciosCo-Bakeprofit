package com.comprasco.bakeprofit.notification.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.comprasco.bakeprofit.notification.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByUserIdAndPriceId(Long userId, Long priceId);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadAtIsNull(Long userId);

    /** Los 50 avisos más recientes del usuario (el contador de no leídos va aparte). */
    List<Notification> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

        /**
     * Borra todos los avisos de un usuario (eliminación de cuenta). Debe ejecutarse dentro de una transacción.
     */
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.user.id = :userId")
    void purgeByUserId(@Param("userId") Long userId);
}