package com.ferreteria.losmaestros.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Producto y cantidad solicitada para una orden.")
public record OrdenItemRequest(
        @Schema(description = "Identificador del producto existente.", example = "3")
        @NotNull(message = "El id del producto es obligatorio")
        Long productoId,
        @Schema(description = "Cantidad solicitada.", example = "2")
        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        Integer cantidad
) {
}
