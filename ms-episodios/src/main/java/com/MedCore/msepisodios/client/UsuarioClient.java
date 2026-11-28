package com.MedCore.msepisodios.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "msusuarios", path = "/api/v1/usuarios") // nombre registrado en Eureka + ruta base del controller
public interface UsuarioClient {
    @GetMapping("/{id}")
    Object buscarPorId(@PathVariable("id") Long id);
}