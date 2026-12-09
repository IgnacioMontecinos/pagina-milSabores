package com.ferreteria.losmaestros.dto;

import com.ferreteria.losmaestros.domain.EstadoOrden;
import com.ferreteria.losmaestros.domain.TipoEntrega;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Respuesta con la orden registrada.")
public record OrdenResponse(
        @Schema(description = "Identificador de la orden.", example = "15")
        Long id,
        @Schema(description = "Número único de la orden.", example = "MS-20260501-000015")
        String numero,
        @Schema(description = "Fecha y hora de creación.", example = "2026-05-01T14:30:00")
        LocalDateTime fechaCreacion,
        @Schema(description = "Estado actual de la orden.", example = "RECIBIDA")
        EstadoOrden estado,
        @Schema(description = "Nombre de contacto.", example = "Camila Perez")
        String nombreContacto,
        @Schema(description = "Teléfono de contacto.", example = "+56912345678")
        String telefonoContacto,
        @Schema(description = "Correo de contacto.", example = "cliente@correo.cl")
        String correoContacto,
        @Schema(description = "Tipo de entrega.", example = "RETIRO_EN_TIENDA")
        TipoEntrega tipoEntrega,
        @Schema(description = "Dirección de entrega.")
        String direccionEntrega,
        @Schema(description = "Comuna de entrega.")
        String comunaEntrega,
        @Schema(description = "Región de entrega.")
        String regionEntrega,
        @Schema(description = "Comentarios del cliente.")
        String comentarios,
        @Schema(description = "Total calculado por el servidor.", example = "68320.00")
        BigDecimal total,
        @Schema(description = "Detalle de productos de la orden.")
        List<DetalleOrdenResponse> items
) {
}
