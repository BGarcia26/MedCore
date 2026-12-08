package com.MedCore.mslotes.controller;

import com.MedCore.mslotes.model.Lote;
import com.MedCore.mslotes.service.LoteService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/lotes")
public class LoteController {

    @Autowired
    private LoteService service;

    @GetMapping
    public List<Lote> listar() {
        return service.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Lote> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<Lote> crear(@Valid @RequestBody Lote lote) {
        Lote creado = service.guardar(lote);
        return ResponseEntity.created(URI.create("/api/v1/lotes/" + creado.getIdLote())).body(creado);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Lote> editar(@PathVariable Long id, @Valid @RequestBody Lote lote) {
        return ResponseEntity.ok(service.actualizar(id, lote));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
