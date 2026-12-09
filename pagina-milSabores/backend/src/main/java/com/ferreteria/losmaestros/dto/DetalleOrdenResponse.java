package com.ferreteria.losmaestros.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Detalle de un producto dentro de una orden.")
public record DetalleOrdenResponse(
        @Schema(description = "Identificador del producto.", example = "3")
        Long productoId,
        @Schema(description = "Código del producto al momento de la compra.", example = "HE-001")
        String codigoProducto,
        @Schema(description = "Nombre del producto al momento de la compra.", example = "Taladro percutor 800 W")
        String nombreProducto,
        @Schema(description = "Cantidad comprada.", example = "2")
        Integer cantidad,
        @Schema(description = "Precio unitario al momento de la compra.", example = "59990.00")
        BigDecimal precioUnitario,
        @Schema(description = "Subtotal de la línea.", example = "119980.00")
        BigDecimal subtotal
) {
}
