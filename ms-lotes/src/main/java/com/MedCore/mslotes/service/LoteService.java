package com.MedCore.mslotes.service;

import com.MedCore.mslotes.client.InsumoClient;
import com.MedCore.mslotes.exception.RecursoNoEncontradoException;
import com.MedCore.mslotes.exception.ReglaNegocioException;
import com.MedCore.mslotes.model.Lote;
import com.MedCore.mslotes.repository.LoteRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LoteService {

    @Autowired
    private LoteRepository repository;

    @Autowired
    private InsumoClient insumoClient;

    public List<Lote> listarTodos() {
        return repository.findAll();
    }

    public Lote buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Lote no encontrado con ID: " + id));
    }

    public Lote guardar(Lote lote) {
        validarInsumo(lote.getIdInsumo());
        return repository.save(lote);
    }

    public Lote actualizar(Long id, Lote detalles) {
        Lote lote = buscarPorId(id);
        lote.setCodigoLote(detalles.getCodigoLote());
        lote.setFechaVencimiento(detalles.getFechaVencimiento());
        lote.setCantidadInicial(detalles.getCantidadInicial());
        return repository.save(lote);
    }

    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: el lote " + id + " no existe");
        }
        repository.deleteById(id);
    }

    private void validarInsumo(Long idInsumo) {
        try {
            insumoClient.buscarInsumoPorId(idInsumo);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede registrar el lote: el insumo " + idInsumo + " no existe");
        }
    }
}
