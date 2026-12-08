package com.MedCore.msusuarios.service;

import com.MedCore.msusuarios.dto.UsuarioDTO;
import com.MedCore.msusuarios.exception.RecursoNoEncontradoException;
import com.MedCore.msusuarios.exception.ReglaNegocioException;
import com.MedCore.msusuarios.model.Usuario;
import com.MedCore.msusuarios.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UsuarioService {

    @Autowired
    private UsuarioRepository repository;

    public List<UsuarioDTO> listarTodos() {
        return repository.findAll().stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    public UsuarioDTO guardar(Usuario usuario) {
        return convertirADTO(repository.save(usuario));
    }

    public UsuarioDTO buscarPorId(Long id) {
        return convertirADTO(obtener(id));
    }

    /** Actualización: la contraseña es opcional (solo se cambia si viene en el cuerpo). */
    public UsuarioDTO actualizar(Long id, Usuario detalles) {
        Usuario usuario = obtener(id);
        if (detalles.getUsername() == null || detalles.getUsername().isBlank()) {
            throw new ReglaNegocioException("El username es obligatorio");
        }
        usuario.setUsername(detalles.getUsername());
        usuario.setEmail(detalles.getEmail());
        usuario.setRol(detalles.getRol());
        if (detalles.getPassword() != null) {
            if (detalles.getPassword().length() < 6) {
                throw new ReglaNegocioException("La contraseña debe tener al menos 6 caracteres");
            }
            usuario.setPassword(detalles.getPassword());
        }
        return convertirADTO(repository.save(usuario));
    }

    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: el usuario " + id + " no existe");
        }
        repository.deleteById(id);
    }

    private Usuario obtener(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado con id: " + id));
    }

    /** El DTO nunca expone la contraseña. */
    private UsuarioDTO convertirADTO(Usuario usuario) {
        UsuarioDTO dto = new UsuarioDTO();
        dto.setIdUsuario(usuario.getIdUsuario());
        dto.setUsername(usuario.getUsername());
        dto.setEmail(usuario.getEmail());
        dto.setRol(usuario.getRol());
        return dto;
    }
}
