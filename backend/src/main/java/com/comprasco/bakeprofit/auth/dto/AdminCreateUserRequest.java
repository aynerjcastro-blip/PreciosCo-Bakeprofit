package com.comprasco.bakeprofit.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Datos para que un administrador cree la cuenta de un cliente (HU-44, RF40). Sin contraseña: la elige el cliente. */
public record AdminCreateUserRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre no puede superar 100 caracteres")
        String name,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no tiene formato válido")
        @Size(max = 255, message = "El email no puede superar 255 caracteres")
        String email
) {
}