package com.MedCore.mslotes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Entity
@Table(name = "lote")
@Data
public class Lote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idLote;

    @NotNull(message = "El idInsumo es obligatorio")
    private Long idInsumo;

    @NotBlank(message = "El código de lote es obligatorio")
    @Size(max = 50, message = "El código de lote no puede superar 50 caracteres")
    @Column(nullable = false)
    private String codigoLote;

    @NotNull(message = "La fecha de vencimiento es obligatoria (formato yyyy-MM-dd)")
    private LocalDate fechaVencimiento;

    @NotNull(message = "La cantidad inicial es obligatoria")
    @Positive(message = "La cantidad inicial debe ser mayor a 0")
    private Integer cantidadInicial;
}
