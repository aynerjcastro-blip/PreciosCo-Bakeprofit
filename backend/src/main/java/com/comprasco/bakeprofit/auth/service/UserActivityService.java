package com.comprasco.bakeprofit.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.repository.UserActivityDailyRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Registra la actividad de los clientes (HU-45, RF65).
 *
 * <p>Cliente activo = cuenta {@code USER}, activa y no eliminada, que hizo al menos una petición
 * autenticada. Se registra como máximo una vez por minuto por cliente. Registrar la actividad nunca
 * debe romper la petición: cualquier fallo se escribe en el log y se ignora.
 */
@Service
public class UserActivityService {

    /** Los días se cuentan en hora de Colombia, no en UTC. */
    static final ZoneId ACTIVITY_ZONE = ZoneId.of("America/Bogota");

    /** Tiempo mínimo entre dos registros del mismo cliente. */
    static final Duration MIN_INTERVAL = Duration.ofMinutes(1);

    private static final Logger log = LoggerFactory.getLogger(UserActivityService.class);

    private final UserRepository userRepository;
    private final UserActivityDailyRepository dailyRepository;
    private final Clock clock;
    private final Cache<Long, Boolean> recentlyRecorded;

    public UserActivityService(UserRepository userRepository, UserActivityDailyRepository dailyRepository,
            Clock clock) {
        this.userRepository = userRepository;
        this.dailyRepository = dailyRepository;
        this.clock = clock;
        this.recentlyRecorded = Caffeine.newBuilder()
                .expireAfterWrite(MIN_INTERVAL)
                .maximumSize(100_000)
                .ticker(() -> TimeUnit.MILLISECONDS.toNanos(clock.millis()))
                .build();
    }

    /** Registra una petición autenticada de {@code user}; ignora cuentas que no son clientes activos. */
    public void recordActivity(User user) {
        if (!countsAsClient(user)) {
            return;
        }
        Long userId = user.getId();
        // putIfAbsent es atómico: de dos peticiones simultáneas solo una escribe
        if (recentlyRecorded.asMap().putIfAbsent(userId, Boolean.TRUE) != null) {
            return;
        }
        try {
            userRepository.markActive(userId, OffsetDateTime.now(clock));
            dailyRepository.insertIfAbsent(userId, LocalDate.now(clock.withZone(ACTIVITY_ZONE)));
        } catch (RuntimeException ex) {
            // Que la próxima petición vuelva a intentarlo y que esta siga su curso
            recentlyRecorded.invalidate(userId);
            log.warn("No se pudo registrar la actividad del usuario id={}", userId, ex);
        }
    }

    private static boolean countsAsClient(User user) {
        return user != null
                && user.getId() != null
                && user.getRole() == Role.USER
                && Boolean.TRUE.equals(user.getActive())
                && user.getDeletedAt() == null;
    }
}