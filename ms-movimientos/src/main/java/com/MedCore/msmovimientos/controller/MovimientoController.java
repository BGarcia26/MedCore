package com.MedCore.msmovimientos.controller;

import com.MedCore.msmovimientos.dto.MovimientoDTO;
import com.MedCore.msmovimientos.model.Movimiento;
import com.MedCore.msmovimientos.service.MovimientoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/movimientos")
public class MovimientoController {

    @Autowired
    private MovimientoService service;

    @GetMapping
    public List<Movimiento> listar() {
        return service.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Movimiento> obtenerUno(@PathVariable Long id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<Movimiento> crear(@Valid @RequestBody MovimientoDTO movimientoDTO) {
        Movimiento creado = service.registrar(movimientoDTO);
        return ResponseEntity.created(URI.create("/api/v1/movimientos/" + creado.getIdMovimiento())).body(creado);
    }

    /** Actualización parcial: solo cantidad y/o motivo. */
    @PutMapping("/{id}")
    public ResponseEntity<Movimiento> editar(@PathVariable Long id, @RequestBody MovimientoDTO movimientoDTO) {
        return ResponseEntity.ok(service.actualizar(id, movimientoDTO));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
