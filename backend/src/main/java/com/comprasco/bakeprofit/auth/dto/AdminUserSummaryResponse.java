package com.comprasco.bakeprofit.auth.dto;

import java.time.LocalDate;

/**
 * Resumen de clientes para las tarjetas del panel (HU-44). Solo cuenta cuentas de clientes
 * (rol USER) no eliminadas, igual que el listado.
 *
 * @param total               clientes registrados
 * @param active              clientes activos
 * @param premium             clientes con plan Premium
 * @param registeredThisMonth registrados desde el día 1 del mes en curso hasta hoy
 * @param registeredLastMonth registrados en el mes anterior completo (para comparar)
 * @param monthStart          primer día del mes en curso
 */
public record AdminUserSummaryResponse(
        long total,
        long active,
        long premium,
        long registeredThisMonth,
        long registeredLastMonth,
        LocalDate monthStart) {
}
