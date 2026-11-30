package com.comprasco.bakeprofit.subscription.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.comprasco.bakeprofit.ai.service.AiQuotaService;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.follow.repository.FollowRepository;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse.FollowUsage;
import com.comprasco.bakeprofit.subscription.dto.AccountPlanResponse.MonthlyUsage;

class AccountPlanServiceTest {

    @Test
    void uninitializedLegacyAccountGetsFreeLimitsAndZeroUsage() {
        UserRepository users = mock(UserRepository.class);
        FollowRepository follows = mock(FollowRepository.class);
        AiQuotaService quotas = new AiQuotaService(users, 31, 12);
        AccountPlanService accountPlans = new AccountPlanService(users, follows, quotas, 6, 150);
        User legacyAccount = new User();
        when(users.findById(42L)).thenReturn(Optional.of(legacyAccount));

        assertThat(accountPlans.getAccountPlan(42L)).isEqualTo(new AccountPlanResponse(Plan.FREE,
                new MonthlyUsage(0, 31, null),
                new MonthlyUsage(0, 12, null),
                new FollowUsage(0, 6), 150));
        verifyNoInteractions(follows);
    }
}
