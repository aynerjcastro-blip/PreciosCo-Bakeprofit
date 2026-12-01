package com.comprasco.bakeprofit.auth.controllers;

import java.net.URI;

import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.auth.dto.AdminAuditEntryResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserSummaryResponse;
import com.comprasco.bakeprofit.auth.service.AdminUserSummaryService;
import com.comprasco.bakeprofit.auth.dto.AdminCreateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUpdateUserRequest;
import com.comprasco.bakeprofit.auth.dto.AdminUserCreatedResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserSearchCriteria;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.security.CurrentUser;
import com.comprasco.bakeprofit.auth.service.AccountDeletionService;
import com.comprasco.bakeprofit.auth.service.AdminAuditService;
import com.comprasco.bakeprofit.auth.service.AdminUserCreationService;
import com.comprasco.bakeprofit.auth.service.AdminUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Gestión de cuentas de clientes por el administrador (HU-44, SCRUM-377).
 * Todo el controlador exige el rol ADMIN.
 */
@Tag(name = "Administración de usuarios")
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    static final String DEFAULT_PAGE_SIZE = "20";

    private final AdminUserService adminUserService;
    private final AdminUserCreationService adminUserCreationService;
    private final AdminAuditService adminAuditService;
    private final AccountDeletionService accountDeletionService;
    private final AdminUserSummaryService adminUserSummaryService;

    public AdminUserController(AdminUserService adminUserService,
            AdminUserCreationService adminUserCreationService,
            AdminAuditService adminAuditService,
            AccountDeletionService accountDeletionService,
            AdminUserSummaryService adminUserSummaryService) {
        this.adminUserService = adminUserService;
        this.adminUserCreationService = adminUserCreationService;
        this.adminAuditService = adminAuditService;
        this.accountDeletionService = accountDeletionService;
        this.adminUserSummaryService = adminUserSummaryService;
    }

    @Operation(summary = "Listar y filtrar clientes",
            description = "Solo cuentas de clientes (rol USER, no eliminadas), de la más reciente a la más antigua. "
                    + "Todos los filtros son opcionales y se combinan")
    @ApiResponse(responseCode = "200", description = "Página de clientes")
    @ApiResponse(responseCode = "400", description = "Valor de plan inválido")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping
    public ResponseEntity<PagedModel<AdminUserResponse>> search(
            @Parameter(description = "Texto del nombre o del correo; sin tildes ni mayúsculas")
            @RequestParam(required = false) String q,
            @Parameter(description = "true solo activos, false solo inactivos; sin enviar, todos")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Plan: FREE o PREMIUM")
            @RequestParam(required = false) Plan plan,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminUserService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        AdminUserSearchCriteria criteria = AdminUserSearchCriteria.of(q, active, plan);
        return ResponseEntity.ok(adminUserService.search(criteria, page, size));
    }

    @Operation(summary = "Resumen de clientes",
            description = "Total, activos, Premium y registros del mes en curso y del anterior, para las "
                    + "tarjetas del panel. Mismo universo que el listado (clientes no eliminados)")
    @ApiResponse(responseCode = "200", description = "Resumen")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @GetMapping("/summary")
    public ResponseEntity<AdminUserSummaryResponse> summary() {
        return ResponseEntity.ok(adminUserSummaryService.summary());
    }

    @Operation(summary = "Consultar cliente por ID")
    @ApiResponse(responseCode = "200", description = "Datos del cliente")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador o la cuenta no es de un cliente")
    @ApiResponse(responseCode = "404", description = "Id no existe o la cuenta fue eliminada")
    @GetMapping("/{id}")
    public ResponseEntity<AdminUserResponse> findById(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.findById(id));
    }

    @Operation(summary = "Consultar el historial de un cliente",
            description = "Acciones de administradores sobre la cuenta, de la más reciente a la más antigua. "
                    + "Incluye cuentas eliminadas")
    @ApiResponse(responseCode = "200", description = "Página del historial")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador o la cuenta no es de un cliente")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @GetMapping("/{id}/history")
    public ResponseEntity<PagedModel<AdminAuditEntryResponse>> history(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id,
            @Parameter(description = "Página (desde 0)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página (máximo " + AdminAuditService.MAX_PAGE_SIZE + ")")
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        return ResponseEntity.ok(adminAuditService.history(id, page, size));
    }

    @Operation(summary = "Crear cuenta de cliente",
            description = "Crea un cliente activo (rol USER) con una contraseña aleatoria que nadie ve y le envía un enlace "
                    + "para elegir la suya. Si el correo no pudo enviarse, la cuenta se crea igual y emailSent es false")
    @ApiResponse(responseCode = "201", description = "Cuenta creada")
    @ApiResponse(responseCode = "400", description = "Nombre o email inválidos")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "409", description = "Ya existe una cuenta con ese email")
    @PostMapping
    public ResponseEntity<AdminUserCreatedResponse> create(
            @Valid @RequestBody AdminCreateUserRequest request,
            @CurrentUser User admin) {
        AdminUserCreatedResponse created = adminUserCreationService.create(request, admin.getId());
        return ResponseEntity
                .created(URI.create("/api/admin/users/" + created.user().id()))
                .body(created);
    }

    @Operation(summary = "Editar cuenta de cliente",
            description = "Cambia el nombre y el correo. Si cambia el correo, la sesión abierta del cliente deja de servir "
                    + "y debe iniciar sesión con el correo nuevo. Las cuentas de Google no pueden cambiar de correo")
    @ApiResponse(responseCode = "200", description = "Cuenta actualizada")
    @ApiResponse(responseCode = "400", description = "Nombre o email inválidos")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador, la cuenta no es de un cliente o es de Google y se cambió el correo")
    @ApiResponse(responseCode = "404", description = "Id no existe o la cuenta fue eliminada")
    @ApiResponse(responseCode = "409", description = "El email ya pertenece a otra cuenta")
    @PutMapping("/{id}")
    public ResponseEntity<AdminUserResponse> update(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateUserRequest request,
            @CurrentUser User admin) {
        return ResponseEntity.ok(adminUserService.update(id, request, admin.getId()));
    }

    @Operation(summary = "Eliminar cuenta de cliente",
            description = "Anonimiza la cuenta (nombre, correo y contraseña se pierden) y borra sus seguimientos y avisos. "
                    + "Conserva pagos, suscripciones y calificaciones. Es irreversible")
    @ApiResponse(responseCode = "204", description = "Cuenta eliminada")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador, intentó eliminarse a sí mismo o la cuenta no es de un cliente")
    @ApiResponse(responseCode = "404", description = "Id no existe o la cuenta ya fue eliminada")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id de la cuenta de cliente")
            @PathVariable Long id,
            @CurrentUser User admin) {
        accountDeletionService.deleteAccount(id, admin.getId());
        return ResponseEntity.noContent().build();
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