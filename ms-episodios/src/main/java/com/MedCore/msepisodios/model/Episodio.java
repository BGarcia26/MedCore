package com.MedCore.msepisodios.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Atención clínica de un paciente. Un episodio usa uno o varios insumos:
 * relación 1 a N con DetalleEpisodio (lado dueño de la relación: DetalleEpisodio.episodio).
 */
@Entity
@Table(name = "episodio")
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Episodio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long idEpisodio;

    @NotBlank(message = "El nombre del paciente es obligatorio")
    @Size(max = 120, message = "El nombre del paciente no puede superar 120 caracteres")
    @Column(nullable = false, length = 120)
    private String nombrePaciente;

    @NotBlank(message = "El RUT del paciente es obligatorio")
    @Pattern(regexp = "^\\d{7,8}-[\\dkK]$", message = "El RUT debe tener el formato 12345678-9")
    @Column(nullable = false, length = 12)
    private String rutPaciente;

    @NotNull(message = "El idMedico es obligatorio")
    @Column(name = "id_usuario", nullable = false)
    private Long idMedico;

    @Size(max = 500, message = "La descripción no puede superar 500 caracteres")
    @Column(length = 500)
    private String descripcion;

    private LocalDateTime fechaIngreso;

    /**
     * Insumos usados en la atención. cascade = ALL: se guardan y borran junto con el episodio;
     * orphanRemoval: un detalle quitado de la lista se elimina de la BD.
     */
    @Valid
    @NotEmpty(message = "El episodio debe registrar al menos un insumo utilizado")
    @OneToMany(mappedBy = "episodio", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonManagedReference
    @ToString.Exclude
    private List<DetalleEpisodio> detalles = new ArrayList<>();

    /** Mantiene sincronizados los dos lados de la relación bidireccional. */
    public void agregarDetalle(DetalleEpisodio detalle) {
        detalle.setEpisodio(this);
        detalles.add(detalle);
    }

    @PrePersist
    protected void onCreate() {
        this.fechaIngreso = LocalDateTime.now();
    }
}
