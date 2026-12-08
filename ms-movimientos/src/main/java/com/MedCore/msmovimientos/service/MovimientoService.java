package com.MedCore.msmovimientos.service;

import com.MedCore.msmovimientos.client.InsumoClient;
import com.MedCore.msmovimientos.dto.MovimientoDTO;
import com.MedCore.msmovimientos.exception.RecursoNoEncontradoException;
import com.MedCore.msmovimientos.exception.ReglaNegocioException;
import com.MedCore.msmovimientos.model.Movimiento;
import com.MedCore.msmovimientos.repository.MovimientoRepository;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MovimientoService {

    @Autowired
    private MovimientoRepository repository;

    @Autowired
    private InsumoClient insumoClient;

    public List<Movimiento> listarTodos() {
        return repository.findAll();
    }

    public Movimiento buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Movimiento no encontrado con ID: " + id));
    }

    /**
     * Registra una ENTRADA o SALIDA y actualiza el stock en ms-insumos (Feign).
     * Si la salida deja el stock bajo el mínimo, ms-insumos publica el evento en SQS.
     * Si no hay stock suficiente, ms-insumos responde 400 y ese error se reenvía al cliente.
     */
    public Movimiento registrar(MovimientoDTO dto) {
        validarInsumo(dto.getIdInsumo());

        String tipo = dto.getTipo().toUpperCase();
        int cantidadAjustada = tipo.equals("SALIDA") ? -dto.getCantidad() : dto.getCantidad();
        insumoClient.actualizarStock(dto.getIdInsumo(), cantidadAjustada);

        Movimiento movimiento = new Movimiento();
        movimiento.setIdInsumo(dto.getIdInsumo());
        movimiento.setCantidad(dto.getCantidad());
        movimiento.setTipo(tipo);
        movimiento.setMotivo(dto.getMotivo());
        return repository.save(movimiento);
    }

    /** Corrige el motivo o la cantidad registrada de un movimiento (no vuelve a mover stock). */
    public Movimiento actualizar(Long id, MovimientoDTO detalles) {
        Movimiento mov = buscarPorId(id);
        if (detalles.getCantidad() != null) {
            if (detalles.getCantidad() <= 0) {
                throw new ReglaNegocioException("La cantidad debe ser mayor a 0");
            }
            mov.setCantidad(detalles.getCantidad());
        }
        if (detalles.getMotivo() != null) {
            mov.setMotivo(detalles.getMotivo());
        }
        return repository.save(mov);
    }

    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: el movimiento " + id + " no existe");
        }
        repository.deleteById(id);
    }

    private void validarInsumo(Long idInsumo) {
        try {
            insumoClient.buscarInsumoPorId(idInsumo);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede registrar el movimiento: el insumo " + idInsumo + " no existe");
        }
    }
}
