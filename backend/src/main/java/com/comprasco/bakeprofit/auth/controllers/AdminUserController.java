package com.comprasco.bakeprofit.auth.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.security.CurrentUser;
import com.comprasco.bakeprofit.auth.service.AdminUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Gestión de cuentas de clientes por el administrador (HU-44, SCRUM-377).
 * Todo el controlador exige el rol ADMIN.
 */
@Tag(name = "Administración de usuarios")
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @Operation(summary = "Desactivar cuenta de cliente",
            description = "Cambia la cuenta a inactiva. Su sesión deja de servir de inmediato. Si ya estaba inactiva no hace nada")
    @ApiResponse(responseCode = "204", description = "Cuenta desactivada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador, intentó desactivarse a sí mismo o la cuenta no es de un cliente")
    @ApiResponse(responseCode = "404", description = "Id no existe o la cuenta fue eliminada")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id,
            @CurrentUser User admin) {
        adminUserService.deactivate(id, admin.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Activar cuenta de cliente",
            description = "Cambia la cuenta a activa y limpia el bloqueo temporal por intentos fallidos")
    @ApiResponse(responseCode = "204", description = "Cuenta activada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador o la cuenta no es de un cliente")
    @ApiResponse(responseCode = "404", description = "Id no existe o la cuenta fue eliminada")
    @PatchMapping("/{id}/activate")
    public ResponseEntity<Void> activate(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id,
            @CurrentUser User admin) {
        adminUserService.activate(id, admin.getId());
        return ResponseEntity.noContent().build();
    }
}