package com.MedCore.msmovimientos.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;


@FeignClient(name = "msinsumos", path = "/api/v1/insumos") // nombre registrado en Eureka + ruta base del controller
public interface InsumoClient {

    @GetMapping("/{id}")
    Object buscarInsumoPorId(@PathVariable("id") Long id); 

    @PostMapping("/{id}/actualizar-stock")
    void actualizarStock(@PathVariable("id") Long id, @RequestBody Integer cantidad);
}