package com.MedCore.msalertas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "alerta")
@Data
public class Alerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idAlerta;

    @NotNull(message = "El idInsumo es obligatorio")
    private Long idInsumo;

    @NotBlank(message = "El mensaje es obligatorio")
    @Size(max = 255, message = "El mensaje no puede superar 255 caracteres")
    private String mensaje;

    @NotBlank(message = "El nivel de prioridad es obligatorio")
    @Pattern(regexp = "CRITICA|ALTA|MEDIA|BAJA", message = "El nivel de prioridad debe ser CRITICA, ALTA, MEDIA o BAJA")
    private String nivelPrioridad;

    private LocalDateTime fechaGeneracion;

    @PrePersist
    protected void onCreate() {
        this.fechaGeneracion = LocalDateTime.now();
    }
}
