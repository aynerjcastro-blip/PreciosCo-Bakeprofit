package com.comprasco.bakeprofit.subscription.repository;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.subscription.entity.Subscription;
import com.comprasco.bakeprofit.subscription.entity.SubscriptionStatus;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    interface DueSubscription {
        Long getId();
        Long getUserId();
    }

    @Query("""
        SELECT s.id AS id, s.user.id AS userId FROM Subscription s
        WHERE s.plan = PREMIUM AND s.status = ACTIVE AND s.endsAt <= :now ORDER BY s.id
        """)
    List<DueSubscription> findDuePremium(@Param("now") OffsetDateTime now);

    @Modifying
    @Query("""
        UPDATE Subscription s SET s.status = EXPIRED
        WHERE s.id = :id AND s.user.id = :userId AND s.plan = PREMIUM AND s.status = ACTIVE AND s.endsAt <= :now
        """)
    int expireIfDue(@Param("id") Long id, @Param("userId") Long userId, @Param("now") OffsetDateTime now);

    boolean existsByUserIdAndPlanAndStatus(Long userId, Plan plan, SubscriptionStatus status);

    List<Subscription> findByUserIdAndStatus(Long userId, SubscriptionStatus status);

    Optional<Subscription> findFirstByUserIdAndPlanAndStatusOrderByIdAsc(Long userId, Plan plan, SubscriptionStatus status);
}
