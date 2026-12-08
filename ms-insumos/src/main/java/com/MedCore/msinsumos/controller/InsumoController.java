package com.MedCore.msinsumos.controller;

import com.MedCore.msinsumos.dto.InsumoDTO;
import com.MedCore.msinsumos.model.Insumo;
import com.MedCore.msinsumos.service.InsumoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/insumos")
public class InsumoController {

    @Autowired
    private InsumoService insumoService;

    @GetMapping
    public List<InsumoDTO> obtenerTodos() {
        return insumoService.listarTodos();
    }

    @GetMapping("/{id}")
    public ResponseEntity<InsumoDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(insumoService.buscarPorId(id));
    }

    /** Crea un insumo: 201 Created con la URL del recurso en el header Location. */
    @PostMapping
    public ResponseEntity<InsumoDTO> crearInsumo(@Valid @RequestBody Insumo insumo) {
        Insumo guardado = insumoService.guardar(insumo);
        return ResponseEntity.created(URI.create("/api/v1/insumos/" + guardado.getIdInsumo()))
                .body(insumoService.buscarPorId(guardado.getIdInsumo()));
    }

    /** Uso interno (Feign): suma o resta stock. Positivo = entrada, negativo = salida. */
    @PostMapping("/{id}/actualizar-stock")
    public ResponseEntity<Void> actualizarStock(@PathVariable("id") Long id, @RequestBody @NotNull Integer cantidad) {
        insumoService.actualizarStock(id, cantidad);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<InsumoDTO> actualizarInsumo(@PathVariable Long id, @Valid @RequestBody Insumo detallesInsumo) {
        return ResponseEntity.ok(insumoService.actualizar(id, detallesInsumo));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarInsumo(@PathVariable Long id) {
        insumoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
