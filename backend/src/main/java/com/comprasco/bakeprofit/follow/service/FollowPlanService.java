package com.comprasco.bakeprofit.follow.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.catalog.entity.Product;
import com.comprasco.bakeprofit.follow.exception.FollowAlreadyExistsException;
import com.comprasco.bakeprofit.follow.exception.FollowLimitExceededException;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;

@Service
public class FollowPlanService {
    private final UserRepository users;
    private final FollowRepository follows;
    private final int freeLimit;

    public FollowPlanService(UserRepository users, FollowRepository follows,
            @Value("${app.plans.free.follow-limit}") int freeLimit) {
        this.users = users;
        this.follows = follows;
        this.freeLimit = freeLimit;
    }

    /** El alta conserva el bloqueo de la cuenta hasta insertar el seguimiento, incluso si queda un único cupo. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkNewFollow(Long userId, Product product) {
        Plan plan = lockedPlan(userId);
        if (follows.existsByUserIdAndProductId(userId, product.getId())) {
            throw new FollowAlreadyExistsException(product.getName());
        }
        if (plan == Plan.FREE && follows.countByUserIdAndBlockedByPlanFalse(userId) >= freeLimit) {
            throw new FollowLimitExceededException(freeLimit);
        }
    }

    @Transactional
    public void reconcileFollowLimitForPlan(Long userId, Plan plan) {
        lockedPlan(userId);
        if (plan == Plan.PREMIUM) {
            follows.unblockForPremium(userId);
        } else {
            follows.applyFreeLimit(userId, freeLimit);
        }
    }

    private Plan lockedPlan(Long userId) {
        return users.lockAndReadPlan(userId).map(Plan::valueOf)
            .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado"));
    }
}
