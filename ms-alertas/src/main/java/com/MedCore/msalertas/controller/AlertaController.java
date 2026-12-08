package com.MedCore.msalertas.controller;

import com.MedCore.msalertas.model.Alerta;
import com.MedCore.msalertas.service.AlertaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/alertas")
public class AlertaController {

    @Autowired
    private AlertaService service;

    @GetMapping
    public List<Alerta> listar() {
        return service.listarTodas();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Alerta> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    /** La usa la Lambda medcore-procesar-alerta (vía API Gateway) y también clientes directos. */
    @PostMapping
    public ResponseEntity<Alerta> crear(@Valid @RequestBody Alerta alerta) {
        Alerta creada = service.registrar(alerta);
        return ResponseEntity.created(URI.create("/api/v1/alertas/" + creada.getIdAlerta())).body(creada);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Alerta> editar(@PathVariable Long id, @Valid @RequestBody Alerta alerta) {
        return ResponseEntity.ok(service.actualizar(id, alerta));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
