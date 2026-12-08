package com.MedCore.msmovimientos.exception;

/**
 * Se lanza cuando la petición es válida en forma pero viola una regla del negocio
 * (stock insuficiente, referencia a un recurso inexistente, etc.). Se traduce a 400 Bad Request.
 */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
