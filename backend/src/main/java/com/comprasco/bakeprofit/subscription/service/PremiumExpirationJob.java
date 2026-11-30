package com.comprasco.bakeprofit.subscription.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.follow.service.FollowPlanService;
import com.comprasco.bakeprofit.subscription.entity.SubscriptionStatus;
import com.comprasco.bakeprofit.subscription.repository.SubscriptionRepository;
import com.comprasco.bakeprofit.subscription.repository.SubscriptionRepository.DueSubscription;

@Component
public class PremiumExpirationJob {
    private static final Logger log = LoggerFactory.getLogger(PremiumExpirationJob.class);

    private final Clock clock;
    private final SubscriptionRepository subscriptions;
    private final UserRepository users;
    private final FollowPlanService follows;
    private final TransactionTemplate perSubscription;

    public PremiumExpirationJob(Clock clock, SubscriptionRepository subscriptions, UserRepository users,
            FollowPlanService follows, PlatformTransactionManager transactions) {
        this.clock = clock;
        this.subscriptions = subscriptions;
        this.users = users;
        this.follows = follows;
        this.perSubscription = new TransactionTemplate(transactions);
        perSubscription.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(initialDelayString = "${app.premium.expiration.initial-delay}",
               fixedDelayString = "${app.premium.expiration.fixed-delay}")
    public void run() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (DueSubscription due : subscriptions.findDuePremium(now)) {
            try {
                perSubscription.executeWithoutResult(tx -> expire(due, now));
            } catch (RuntimeException failure) {
                log.error("No se pudo vencer la suscripción {}", due.getId(), failure);
            }
        }
    }

    /** El webhook y el vencimiento se serializan por cuenta. La condición se vuelve a evaluar tras obtener el bloqueo. */
    private void expire(DueSubscription due, OffsetDateTime now) {
        Long userId = due.getUserId();
        if (users.lockAndReadPlan(userId).isEmpty() || subscriptions.expireIfDue(due.getId(), userId, now) == 0) {
            return;
        }
        if (!subscriptions.existsByUserIdAndPlanAndStatus(userId, Plan.PREMIUM, SubscriptionStatus.ACTIVE)) {
            users.updatePlan(userId, Plan.FREE);
            follows.reconcileFollowLimitForPlan(userId, Plan.FREE);
        }
    }
}
