package com.MedCore.msmermas.service;

import com.MedCore.msmermas.client.InsumoClient;
import com.MedCore.msmermas.dto.MermaDTO;
import com.MedCore.msmermas.exception.RecursoNoEncontradoException;
import com.MedCore.msmermas.exception.ReglaNegocioException;
import com.MedCore.msmermas.model.Merma;
import com.MedCore.msmermas.repository.MermaRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MermaService {

    @Autowired
    private MermaRepository repository;

    @Autowired
    private InsumoClient insumoClient;

    public List<Merma> listarTodas() {
        return repository.findAll();
    }

    public Merma buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Merma no encontrada con ID: " + id));
    }

    /**
     * Registra una merma y descuenta el stock en ms-insumos (Feign).
     * Si no hay stock suficiente, ms-insumos responde 400 y ese error se reenvía al cliente.
     */
    public Merma registrar(MermaDTO dto) {
        validarInsumo(dto.getIdInsumo());
        insumoClient.actualizarStock(dto.getIdInsumo(), -Math.abs(dto.getCantidad()));

        Merma merma = new Merma();
        merma.setIdInsumo(dto.getIdInsumo());
        merma.setCantidad(dto.getCantidad());
        merma.setMotivo(dto.getMotivo());
        return repository.save(merma);
    }

    public Merma actualizar(Long id, Merma detalles) {
        Merma merma = buscarPorId(id);
        merma.setCantidad(detalles.getCantidad());
        merma.setMotivo(detalles.getMotivo());
        return repository.save(merma);
    }

    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: la merma " + id + " no existe");
        }
        repository.deleteById(id);
    }

    private void validarInsumo(Long idInsumo) {
        try {
            insumoClient.buscarInsumoPorId(idInsumo);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede registrar la merma: el insumo " + idInsumo + " no existe");
        }
    }
}
