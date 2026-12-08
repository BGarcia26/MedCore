package com.MedCore.msmermas.controller;

import com.MedCore.msmermas.dto.MermaDTO;
import com.MedCore.msmermas.model.Merma;
import com.MedCore.msmermas.service.MermaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/mermas")
public class MermaController {

    @Autowired
    private MermaService service;

    @GetMapping
    public List<Merma> listar() {
        return service.listarTodas();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Merma> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<Merma> registrar(@Valid @RequestBody MermaDTO dto) {
        Merma creada = service.registrar(dto);
        return ResponseEntity.created(URI.create("/api/v1/mermas/" + creada.getIdMerma())).body(creada);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Merma> editar(@PathVariable Long id, @Valid @RequestBody Merma merma) {
        return ResponseEntity.ok(service.actualizar(id, merma));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
