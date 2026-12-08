package com.MedCore.msepisodios.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Insumo utilizado en un episodio clínico (N detalles pertenecen a 1 episodio).
 * Es el lado dueño de la relación: la tabla detalle_episodio tiene la FK id_episodio.
 * El insumo vive en otro microservicio (ms-insumos), por eso aquí solo se guarda su id.
 */
@Entity
@Table(name = "detalle_episodio")
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class DetalleEpisodio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long idDetalle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_episodio", nullable = false)
    @JsonBackReference
    @ToString.Exclude
    private Episodio episodio;

    @NotNull(message = "El idInsumo es obligatorio en cada detalle")
    @Column(name = "id_insumo", nullable = false)
    private Long idInsumo;

    @NotNull(message = "La cantidad es obligatoria en cada detalle")
    @Positive(message = "La cantidad utilizada debe ser mayor a 0")
    @Column(nullable = false)
    private Integer cantidad;
}
