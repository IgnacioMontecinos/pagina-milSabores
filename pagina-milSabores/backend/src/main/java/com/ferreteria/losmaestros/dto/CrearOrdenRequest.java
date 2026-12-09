package com.ferreteria.losmaestros.dto;

import com.ferreteria.losmaestros.domain.TipoEntrega;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "Solicitud para crear una orden de compra.")
public record CrearOrdenRequest(
        @Schema(description = "Nombre de la persona de contacto.", example = "Camila Perez")
        @NotBlank(message = "El nombre de contacto es obligatorio")
        @Size(max = 120, message = "El nombre de contacto no puede superar 120 caracteres")
        String nombreContacto,
        @Schema(description = "Teléfono de contacto.", example = "+56912345678")
        @NotBlank(message = "El teléfono de contacto es obligatorio")
        @Size(max = 30, message = "El teléfono de contacto no puede superar 30 caracteres")
        String telefonoContacto,
        @Schema(description = "Correo de contacto opcional.", example = "cliente@correo.cl")
        @Email(message = "El correo de contacto no es válido")
        @Size(max = 120, message = "El correo de contacto no puede superar 120 caracteres")
        String correoContacto,
        @Schema(description = "Tipo de entrega solicitado.", example = "RETIRO_EN_TIENDA")
        @NotNull(message = "El tipo de entrega es obligatorio")
        TipoEntrega tipoEntrega,
        @Schema(description = "Dirección de entrega. Obligatoria cuando el tipo de entrega es DESPACHO.", example = "Av. Principal 123")
        @Size(max = 300, message = "La dirección de entrega no puede superar 300 caracteres")
        String direccionEntrega,
        @Schema(description = "Comuna de entrega.", example = "Santiago")
        @Size(max = 80, message = "La comuna de entrega no puede superar 80 caracteres")
        String comunaEntrega,
        @Schema(description = "Región de entrega.", example = "Metropolitana de Santiago")
        @Size(max = 80, message = "La región de entrega no puede superar 80 caracteres")
        String regionEntrega,
        @Schema(description = "Comentarios opcionales del cliente.", example = "Retiro después de las 15:00")
        @Size(max = 500, message = "Los comentarios no pueden superar 500 caracteres")
        String comentarios,
        @Schema(description = "Detalle de productos solicitados.")
        @NotEmpty(message = "La orden debe contener al menos un producto")
        List<@Valid @NotNull OrdenItemRequest> items
) {
}
