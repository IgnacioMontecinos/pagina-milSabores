package com.ferreteria.losmaestros.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Solicitud de registro de usuario.")
public record RegistroRequest(
        @Schema(description = "Nombre de usuario.", example = "cliente1")
        @NotBlank(message = "El nombre de usuario es obligatorio")
        @Size(min = 3, max = 80, message = "El nombre de usuario debe tener entre 3 y 80 caracteres")
        String username,
        @Schema(description = "Contraseña del usuario.", example = "MiClave123!")
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, max = 100, message = "La contraseña debe tener entre 6 y 100 caracteres")
        String password,
        @Schema(description = "Nombre visible del usuario.", example = "Cliente Nuevo")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
        String nombre
) {
}
