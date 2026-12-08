package com.MedCore.msmovimientos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MovimientoDTO {

    @NotNull(message = "El idInsumo es obligatorio")
    private Long idInsumo;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a 0")
    private Integer cantidad;

    @NotBlank(message = "El tipo es obligatorio")
    @Pattern(regexp = "(?i)ENTRADA|SALIDA", message = "El tipo debe ser ENTRADA o SALIDA")
    private String tipo;

    @Size(max = 255, message = "El motivo no puede superar 255 caracteres")
    private String motivo;
}
