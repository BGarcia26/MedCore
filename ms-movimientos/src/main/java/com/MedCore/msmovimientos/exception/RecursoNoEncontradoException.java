package com.MedCore.msmovimientos.exception;

/**
 * Se lanza cuando el recurso pedido no existe. El manejador global la traduce a 404 Not Found.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
