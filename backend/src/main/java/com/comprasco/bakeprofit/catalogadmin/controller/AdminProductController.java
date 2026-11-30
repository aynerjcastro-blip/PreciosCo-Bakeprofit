package com.comprasco.bakeprofit.catalogadmin.controller;

import java.net.URI;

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
import org.springframework.web.bind.annotation.RestController;

import com.comprasco.bakeprofit.catalog.dto.ProductRequest;
import com.comprasco.bakeprofit.catalogadmin.dto.AdminProductResponse;
import com.comprasco.bakeprofit.catalogadmin.service.AdminProductService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Administración de productos para el panel (HT-26, RF67). Todo el controlador exige el rol ADMIN
 * (RN-09). Las rutas públicas de {@code /api/products} no cambian, y marcar un producto como de
 * fórmula médica sigue en {@code /api/products/{id}/prescription/...}.
 */
@Tag(name = "Catálogo admin · Productos")
@RestController
@RequestMapping("/api/admin/catalog/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {

    private final AdminProductService productService;

    public AdminProductController(AdminProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "Consultar un producto", description = "Devuelve el producto con el id indicado, activo o inactivo")
    @ApiResponse(responseCode = "200", description = "Producto encontrado")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @GetMapping("/{id}")
    public ResponseEntity<AdminProductResponse> findById(
            @Parameter(description = "Id del producto") @PathVariable Long id) {
        return ResponseEntity.ok(productService.findById(id));
    }

    @Operation(summary = "Crear un producto",
            description = "Registra el producto en una categoría hoja activa. La marca, si no existe, se registra")
    @ApiResponse(responseCode = "201", description = "Producto creado")
    @ApiResponse(responseCode = "400", description = "Validación fallida; EAN inválido, de relleno, de uso interno de una tienda o de peso variable; o identidad incoherente (contenido sin unidad, referencia sin marca)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "idCategory no existe")
    @ApiResponse(responseCode = "409", description = "Categoría inactiva, o EAN o marca + referencia ya registrados")
    @PostMapping
    public ResponseEntity<AdminProductResponse> create(
            @Parameter(description = "Datos del producto: nombre, unidad, id de su categoría e identidad opcional")
            @Valid @RequestBody ProductRequest request) {
        AdminProductResponse response = productService.create(request);
        return ResponseEntity
                .created(URI.create("/api/admin/catalog/products/" + response.id()))
                .body(response);
    }

    @Operation(summary = "Modificar un producto",
            description = "Sin ningún campo de identidad (brandName, ean, netContent, unitBase, manufacturerRef) "
                    + "se conserva la identidad existente; con alguno, se reemplaza toda y los omitidos quedan vacíos")
    @ApiResponse(responseCode = "200", description = "Producto modificado")
    @ApiResponse(responseCode = "400", description = "Validación fallida; EAN inválido, de relleno, de uso interno de una tienda o de peso variable; o identidad incoherente (contenido sin unidad, referencia sin marca)")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id o idCategory no existe")
    @ApiResponse(responseCode = "409", description = "Categoría inactiva, o EAN o marca + referencia ya registrados")
    @PutMapping("/{id}")
    public ResponseEntity<AdminProductResponse> update(
            @Parameter(description = "Id del producto") @PathVariable Long id,
            @Parameter(description = "Nuevos datos del producto")
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @Operation(summary = "Activar un producto", description = "Cambia el estado del producto a activo")
    @ApiResponse(responseCode = "204", description = "Producto activado")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Su categoría está inactiva")
    @PatchMapping("/{id}/activate")
    public ResponseEntity<Void> activate(
            @Parameter(description = "Id del producto") @PathVariable Long id) {
        productService.activate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Desactivar un producto", description = "Cambia el estado del producto a inactivo")
    @ApiResponse(responseCode = "204", description = "Producto desactivado")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(
            @Parameter(description = "Id del producto") @PathVariable Long id) {
        productService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Eliminar un producto",
            description = "Borrado físico, solo si nada la referencia: precios, seguimientos, calificaciones, notificaciones o vínculos de SKU")
    @ApiResponse(responseCode = "204", description = "Producto eliminado")
    @ApiResponse(responseCode = "401", description = "Sin sesión")
    @ApiResponse(responseCode = "403", description = "No es administrador")
    @ApiResponse(responseCode = "404", description = "Id no existe")
    @ApiResponse(responseCode = "409", description = "Tiene relaciones: el mensaje dice cuáles y cuántas, y sugiere desactivarlo")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Id del producto") @PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
