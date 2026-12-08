package com.MedCore.msepisodios.controller;

import com.MedCore.msepisodios.model.DetalleEpisodio;
import com.MedCore.msepisodios.model.Episodio;
import com.MedCore.msepisodios.service.EpisodioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/episodios")
public class EpisodioController {

    @Autowired
    private EpisodioService service;

    @GetMapping
    public List<Episodio> listar() {
        return service.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Episodio> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    /** Insumos utilizados en un episodio (lado N de la relación). */
    @GetMapping("/{id}/detalles")
    public List<DetalleEpisodio> detalles(@PathVariable Long id) {
        return service.detallesDe(id);
    }

    @PostMapping
    public ResponseEntity<Episodio> crear(@Valid @RequestBody Episodio episodio) {
        Episodio creado = service.registrar(episodio);
        return ResponseEntity.created(URI.create("/api/v1/episodios/" + creado.getIdEpisodio())).body(creado);
    }

    /** Actualiza datos del paciente y descripción. */
    @PutMapping("/{id}")
    public ResponseEntity<Episodio> actualizar(@PathVariable Long id, @RequestBody Episodio datos) {
        return ResponseEntity.ok(service.actualizar(id, datos));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
