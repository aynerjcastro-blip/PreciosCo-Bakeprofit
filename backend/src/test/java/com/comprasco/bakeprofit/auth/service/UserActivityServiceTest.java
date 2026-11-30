package com.comprasco.bakeprofit.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.repository.UserActivityDailyRepository;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Registro de actividad de clientes (HU-45, RF65). */
@ExtendWith(MockitoExtension.class)
class UserActivityServiceTest {

    private static final Long USER_ID = 7L;
    // 2026-11-30 03:30 UTC es todavía 29-nov a las 22:30 en Colombia (UTC-5)
    private static final Instant START = Instant.parse("2026-11-30T03:30:00Z");

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserActivityDailyRepository dailyRepository;

    private MutableClock clock;
    private UserActivityService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        service = new UserActivityService(userRepository, dailyRepository, clock);
    }

    private User account(Role role, boolean active) {
        User user = new User();
        user.setId(USER_ID);
        user.setRole(role);
        user.setActive(active);
        return user;
    }

    @Test
    void clienteActivo_registraUltimaActividadYElDia() {
        service.recordActivity(account(Role.USER, true));

        verify(userRepository).markActive(USER_ID, OffsetDateTime.ofInstant(START, ZoneOffset.UTC));
        verify(dailyRepository).insertIfAbsent(USER_ID, LocalDate.of(2026, 11, 29));
    }

    @Test
    void elDiaSeCuentaEnHoraDeColombia_noEnUtc() {
        service.recordActivity(account(Role.USER, true));

        verify(dailyRepository, never()).insertIfAbsent(any(), eq(LocalDate.of(2026, 11, 30)));
    }

    @Test
    void administradorYProveedor_noCuentanComoClientes() {
        service.recordActivity(account(Role.ADMIN, true));
        service.recordActivity(account(Role.SUPPLIER, true));

        verifyNoInteractions(userRepository, dailyRepository);
    }

    @Test
    void cuentaInactiva_noSeRegistra() {
        service.recordActivity(account(Role.USER, false));

        verifyNoInteractions(userRepository, dailyRepository);
    }

    @Test
    void cuentaEliminada_noSeRegistra() {
        User deleted = account(Role.USER, true);
        deleted.setDeletedAt(OffsetDateTime.parse("2026-11-20T10:00:00Z"));

        service.recordActivity(deleted);

        verifyNoInteractions(userRepository, dailyRepository);
    }

    @Test
    void usuarioNulo_seIgnora() {
        service.recordActivity(null);

        verifyNoInteractions(userRepository, dailyRepository);
    }

    @Test
    void dosPeticionesEnMenosDeUnMinuto_escribenUnaSolaVez() {
        User user = account(Role.USER, true);

        service.recordActivity(user);
        clock.advanceSeconds(59);
        service.recordActivity(user);

        verify(userRepository, times(1)).markActive(eq(USER_ID), any());
        verify(dailyRepository, times(1)).insertIfAbsent(eq(USER_ID), any());
    }

    @Test
    void pasadoUnMinuto_vuelveAEscribir() {
        User user = account(Role.USER, true);

        service.recordActivity(user);
        clock.advanceSeconds(61);
        service.recordActivity(user);

        verify(userRepository, times(2)).markActive(eq(USER_ID), any());
    }

    @Test
    void siFallaLaBase_noRompeLaPeticionYSeReintentaEnLaSiguiente() {
        User user = account(Role.USER, true);
        doThrow(new IllegalStateException("base caída")).when(userRepository).markActive(eq(USER_ID), any());

        service.recordActivity(user);
        service.recordActivity(user);

        verify(userRepository, times(2)).markActive(eq(USER_ID), any());
    }

    /** Reloj que se puede adelantar, para probar el intervalo mínimo sin dormir. */
    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        private final ZoneId zone;

        MutableClock(Instant start) {
            this(new AtomicReference<>(start), ZoneOffset.UTC);
        }

        private MutableClock(AtomicReference<Instant> now, ZoneId zone) {
            this.now = now;
            this.zone = zone;
        }

        void advanceSeconds(long seconds) {
            now.updateAndGet(i -> i.plusSeconds(seconds));
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId newZone) {
            return new MutableClock(now, newZone);
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }
}