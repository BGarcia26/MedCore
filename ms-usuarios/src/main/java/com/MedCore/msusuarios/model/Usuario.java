package com.MedCore.msusuarios.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Entity
@Table(name = "usuario")
@Data
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long idUsuario;

    @NotBlank(message = "El username es obligatorio")
    @Size(min = 4, max = 50, message = "El username debe tener entre 4 y 50 caracteres")
    @Column(nullable = false, unique = true)
    private String username;

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    @Column(nullable = false)
    private String password;

    @Email(message = "El email no tiene un formato válido")
    private String email;

    @Pattern(regexp = "BODEGUERO|MEDICO|ADMIN|AUDITOR|ENCARGADOCOMPRAS",
             message = "El rol debe ser BODEGUERO, MEDICO, ADMIN, AUDITOR o ENCARGADOCOMPRAS")
    private String rol;
}
