package com.MedCore.msalertas.service;

import com.MedCore.msalertas.client.InsumoClient;
import com.MedCore.msalertas.exception.RecursoNoEncontradoException;
import com.MedCore.msalertas.exception.ReglaNegocioException;
import com.MedCore.msalertas.model.Alerta;
import com.MedCore.msalertas.repository.AlertaRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AlertaService {

    @Autowired
    private AlertaRepository repository;

    @Autowired
    private InsumoClient insumoClient;

    public List<Alerta> listarTodas() {
        return repository.findAll();
    }

    public Alerta buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Alerta no encontrada con ID: " + id));
    }

    public Alerta registrar(Alerta alerta) {
        validarInsumo(alerta.getIdInsumo());
        return repository.save(alerta);
    }

    public Alerta actualizar(Long id, Alerta detalles) {
        Alerta alerta = buscarPorId(id);
        alerta.setMensaje(detalles.getMensaje());
        alerta.setNivelPrioridad(detalles.getNivelPrioridad());
        return repository.save(alerta);
    }

    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: la alerta " + id + " no existe");
        }
        repository.deleteById(id);
    }

    /** Consulta ms-insumos (Feign): si el insumo no existe la alerta no se registra (400). */
    private void validarInsumo(Long idInsumo) {
        try {
            insumoClient.buscarInsumoPorId(idInsumo);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede crear la alerta: el insumo " + idInsumo + " no existe");
        }
    }
}
