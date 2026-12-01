package com.comprasco.bakeprofit.auth.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.comprasco.bakeprofit.auth.dto.AdminUserSummaryResponse;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.comprasco.bakeprofit.auth.repository.UserSpecifications;

/**
 * Cifras de resumen de los clientes para las tarjetas del panel (HU-44): total, activos, Premium y
 * registros del mes comparados con el mes anterior. Mismo universo que el listado: rol USER y
 * cuentas no eliminadas.
 */
@Service
public class AdminUserSummaryService {

    private final UserRepository userRepository;
    private final Clock clock;

    public AdminUserSummaryService(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminUserSummaryResponse summary() {
        Specification<User> consumers = Specification.allOf(
                UserSpecifications.isConsumer(), UserSpecifications.isNotDeleted());

        LocalDate monthStart = LocalDate.now(clock).withDayOfMonth(1);
        LocalDate lastMonthStart = monthStart.minusMonths(1);
        LocalDate nextMonthStart = monthStart.plusMonths(1);

        return new AdminUserSummaryResponse(
                userRepository.count(consumers),
                userRepository.count(consumers.and(UserSpecifications.hasActive(true))),
                userRepository.count(consumers.and(UserSpecifications.hasPlan(Plan.PREMIUM))),
                userRepository.count(consumers.and(UserSpecifications.registeredBetween(
                        monthStart.atStartOfDay(), nextMonthStart.atStartOfDay()))),
                userRepository.count(consumers.and(UserSpecifications.registeredBetween(
                        lastMonthStart.atStartOfDay(), monthStart.atStartOfDay()))),
                monthStart);
    }
}
