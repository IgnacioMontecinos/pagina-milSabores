package com.ferreteria.losmaestros.controller;

import com.ferreteria.losmaestros.domain.EstadoOrden;
import com.ferreteria.losmaestros.dto.CambiarEstadoOrdenRequest;
import com.ferreteria.losmaestros.dto.CrearOrdenRequest;
import com.ferreteria.losmaestros.dto.ErrorResponse;
import com.ferreteria.losmaestros.dto.OrdenResponse;
import com.ferreteria.losmaestros.service.OrdenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Órdenes", description = "Creación y consulta de órdenes de compra")
@RestController
public class OrdenController {

    private final OrdenService servicio;

    public OrdenController(OrdenService servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Crear orden", description = "Crea una orden para el usuario autenticado usando precios y stock actuales del servidor.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Orden creada.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = OrdenResponse.class))),
            @ApiResponse(responseCode = "400", description = "Solicitud inválida o stock insuficiente.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o expirado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/api/ordenes")
    @ResponseStatus(HttpStatus.CREATED)
    public OrdenResponse crear(@Valid @RequestBody CrearOrdenRequest request, Authentication autenticacion) {
        return servicio.crearOrden(autenticacion.getName(), request);
    }

    @Operation(summary = "Mis órdenes", description = "Lista las órdenes del usuario autenticado, de la más reciente a la más antigua.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de órdenes del usuario.",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = OrdenResponse.class)))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o expirado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/api/ordenes/mias")
    public List<OrdenResponse> mias(Authentication autenticacion) {
        return servicio.listarMias(autenticacion.getName());
    }

    @Operation(summary = "Obtener orden por id", description = "Devuelve una orden si pertenece al usuario autenticado o si el usuario es ADMIN.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orden encontrada.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = OrdenResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o expirado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "La orden no pertenece al usuario autenticado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Orden no encontrada.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/api/ordenes/{id}")
    public OrdenResponse obtener(@PathVariable Long id, Authentication autenticacion) {
        return servicio.buscarPorId(id, autenticacion);
    }

    @Operation(summary = "Listar órdenes (admin)", description = "Lista todas las órdenes. Permite filtrar por estado.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de órdenes.",
                    content = @Content(mediaType = "application/json",
                            array = @ArraySchema(schema = @Schema(implementation = OrdenResponse.class)))),
            @ApiResponse(responseCode = "400", description = "Estado inválido.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o expirado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene ROLE_ADMIN.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/api/admin/ordenes")
    public List<OrdenResponse> listarAdmin(
            @Parameter(description = "Estado por el cual filtrar", example = "RECIBIDA")
            @RequestParam(required = false) EstadoOrden estado) {
        return servicio.listarAdmin(estado);
    }

    @Operation(summary = "Cambiar estado de orden (admin)", description = "Actualiza el estado de una orden aplicando reglas de transición.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orden actualizada.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = OrdenResponse.class))),
            @ApiResponse(responseCode = "400", description = "Estado o transición inválida.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido o expirado.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "El usuario no tiene ROLE_ADMIN.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Orden no encontrada.",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/api/admin/ordenes/{id}/estado")
    public OrdenResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody CambiarEstadoOrdenRequest request) {
        return servicio.cambiarEstado(id, request.estado());
    }
}
