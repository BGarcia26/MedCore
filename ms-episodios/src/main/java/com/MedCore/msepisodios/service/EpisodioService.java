package com.MedCore.msepisodios.service;

import com.MedCore.msepisodios.client.InsumoClient;
import com.MedCore.msepisodios.client.UsuarioClient;
import com.MedCore.msepisodios.exception.RecursoNoEncontradoException;
import com.MedCore.msepisodios.exception.ReglaNegocioException;
import com.MedCore.msepisodios.model.DetalleEpisodio;
import com.MedCore.msepisodios.model.Episodio;
import com.MedCore.msepisodios.repository.DetalleEpisodioRepository;
import com.MedCore.msepisodios.repository.EpisodioRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class EpisodioService {

    private static final Logger log = LoggerFactory.getLogger(EpisodioService.class);

    @Autowired
    private EpisodioRepository repository;

    @Autowired
    private DetalleEpisodioRepository detalleRepository;

    @Autowired
    private InsumoClient insumoClient;

    @Autowired
    private UsuarioClient usuarioClient;

    @Transactional(readOnly = true)
    public List<Episodio> listarTodos() {
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public Episodio buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Episodio no encontrado con ID: " + id));
    }

    @Transactional(readOnly = true)
    public List<DetalleEpisodio> detallesDe(Long idEpisodio) {
        buscarPorId(idEpisodio);
        return detalleRepository.findByEpisodioIdEpisodio(idEpisodio);
    }

    /**
     * Registra una atención clínica:
     * 1. valida que el médico exista (ms-usuarios) y que cada insumo exista (ms-insumos);
     * 2. descuenta el stock de cada insumo; si uno falla (p. ej. stock insuficiente)
     *    se devuelve el stock ya descontado (compensación) y no se guarda el episodio;
     * 3. guarda el episodio y sus detalles en cascada (relación 1 a N).
     */
    @Transactional
    public Episodio registrar(Episodio episodio) {
        validarMedico(episodio.getIdMedico());
        episodio.getDetalles().forEach(d -> validarInsumo(d.getIdInsumo()));

        List<DetalleEpisodio> descontados = new ArrayList<>();
        try {
            for (DetalleEpisodio d : episodio.getDetalles()) {
                insumoClient.actualizarStock(d.getIdInsumo(), -Math.abs(d.getCantidad()));
                descontados.add(d);
            }
        } catch (RuntimeException e) {
            compensar(descontados);
            throw e;
        }

        List<DetalleEpisodio> detalles = new ArrayList<>(episodio.getDetalles());
        episodio.getDetalles().clear();
        detalles.forEach(episodio::agregarDetalle);
        return repository.save(episodio);
    }

    /** Actualiza los datos del paciente y la descripción (los insumos ya consumidos no cambian). */
    @Transactional
    public Episodio actualizar(Long id, Episodio datos) {
        Episodio epi = buscarPorId(id);
        epi.setNombrePaciente(datos.getNombrePaciente());
        epi.setRutPaciente(datos.getRutPaciente());
        epi.setDescripcion(datos.getDescripcion());
        return repository.save(epi);
    }

    /** Elimina el episodio y, por cascade + orphanRemoval, todos sus detalles. */
    @Transactional
    public void eliminar(Long id) {
        if (!repository.existsById(id)) {
            throw new RecursoNoEncontradoException("No se puede eliminar: el episodio " + id + " no existe");
        }
        repository.deleteById(id);
    }

    private void validarMedico(Long idMedico) {
        try {
            usuarioClient.buscarPorId(idMedico);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede registrar el episodio: el médico " + idMedico + " no existe");
        }
    }

    private void validarInsumo(Long idInsumo) {
        try {
            insumoClient.buscarInsumoPorId(idInsumo);
        } catch (FeignException.NotFound e) {
            throw new ReglaNegocioException("No se puede registrar el episodio: el insumo " + idInsumo + " no existe");
        }
    }

    /** Devuelve el stock de los insumos que alcanzaron a descontarse antes del error. */
    private void compensar(List<DetalleEpisodio> descontados) {
        for (DetalleEpisodio d : descontados) {
            try {
                insumoClient.actualizarStock(d.getIdInsumo(), Math.abs(d.getCantidad()));
            } catch (RuntimeException ex) {
                log.error("No se pudo devolver {} unidades al insumo {}", d.getCantidad(), d.getIdInsumo(), ex);
            }
        }
    }
}
