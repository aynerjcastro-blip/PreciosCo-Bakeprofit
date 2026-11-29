package com.comprasco.bakeprofit.auth.dto;

import java.time.LocalDateTime;

import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;

/** Datos de un cliente para el panel del administrador. Nunca incluye la contraseña. */
public record AdminUserResponse(
        Long id,
        String name,
        String email,
        boolean active,
        Plan plan,
        AuthProvider authProvider,
        LocalDateTime registrationDate) {

    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                Boolean.TRUE.equals(user.getActive()),
                user.getPlan(),
                user.getAuthProvider(),
                user.getRegistrationDate());
    }
}