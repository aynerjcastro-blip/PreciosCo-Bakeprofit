package com.comprasco.bakeprofit.subscription.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.ai.service.AiQuotaService;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse.FollowUsage;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse.MonthlyUsage;

@Service
public class AccountPlanService {

    public record FreePlanLimits(int aiQueries, int recipes, int follows, int maxMessageChars) {}

    private final UserRepository users;
    private final FollowRepository follows;
    private final AiQuotaService aiQuota;
    private final int freeFollowLimit;
    private final int freeMessageMaxChars;

    public AccountPlanService(UserRepository users, FollowRepository follows, AiQuotaService aiQuota,
            @Value("${app.plans.free.follow-limit}") int freeFollowLimit,
            @Value("${app.ai-quota.free-message-max-chars}") int freeMessageMaxChars) {
        this.users = users;
        this.follows = follows;
        this.aiQuota = aiQuota;
        this.freeFollowLimit = freeFollowLimit;
        this.freeMessageMaxChars = freeMessageMaxChars;
    }

    /** Lee el plan y sus seguimientos en la misma instantánea, incluso durante un cambio de suscripción. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AccountPlanResponse getAccountPlan(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado: " + userId));
        if (user.getPlan() == null) {
            return new AccountPlanResponse(Plan.FREE,
                    new MonthlyUsage(0, aiQuota.limitFor(user), user.getAiQueriesResetAt()),
                    new MonthlyUsage(0, aiQuota.recipeLimitFor(user), user.getAiQueriesResetAt()),
                    new FollowUsage(0, freeFollowLimit), freeMessageMaxChars);
        }

        boolean premium = user.getPlan() == Plan.PREMIUM;
        return new AccountPlanResponse(user.getPlan(),
                new MonthlyUsage(usedOrZero(user.getAiQueriesUsed()), premium ? null : aiQuota.limitFor(user),
                        user.getAiQueriesResetAt()),
                new MonthlyUsage(usedOrZero(user.getAiRecipesUsed()), premium ? null : aiQuota.recipeLimitFor(user),
                        user.getAiQueriesResetAt()),
                new FollowUsage(follows.countByUserIdAndBlockedByPlanFalse(userId), premium ? null : freeFollowLimit),
                premium ? null : freeMessageMaxChars);
    }

    public FreePlanLimits getFreePlanLimits() {
        return new FreePlanLimits(aiQuota.getFreeMonthlyLimit(), aiQuota.getFreeMonthlyRecipeLimit(),
                freeFollowLimit, freeMessageMaxChars);
    }

    private int usedOrZero(Integer used) {
        return used == null ? 0 : used;
    }
}
