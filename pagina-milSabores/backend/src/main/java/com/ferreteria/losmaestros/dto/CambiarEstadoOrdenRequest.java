package com.ferreteria.losmaestros.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import com.ferreteria.losmaestros.domain.EstadoOrden;

@Schema(description = "Solicitud para cambiar el estado de una orden.")
public record CambiarEstadoOrdenRequest(
        @Schema(description = "Nuevo estado de la orden.", example = "EN_PREPARACION")
        @NotNull(message = "El estado es obligatorio")
        EstadoOrden estado
) {
}
