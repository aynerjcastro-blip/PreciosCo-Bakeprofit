package com.comprasco.bakeprofit.auth.dto;

/**
 * Cuenta recién creada por un administrador.
 *
 * @param user      la cuenta creada
 * @param emailSent false si el correo con el enlace no pudo enviarse: la cuenta existe, pero el cliente
 *                  debe usar «¿Olvidaste tu contraseña?» para entrar
 */
public record AdminUserCreatedResponse(AdminUserResponse user, boolean emailSent) {
}