package com.MedCore.msmovimientos.exception;

import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Manejo centralizado de errores: todas las respuestas de error tienen el mismo formato JSON
 * { timestamp, status, error, mensaje, path, campos? } y el código HTTP que corresponde.
 */
@RestControllerAdvice
public class ManejadorGlobalErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalErrores.class);
    private static final Pattern MENSAJE = Pattern.compile("\"mensaje\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private ResponseEntity<Map<String, Object>> respuesta(HttpStatus status, String mensaje,
                                                          HttpServletRequest req, Map<String, String> campos) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("mensaje", mensaje);
        body.put("path", req.getRequestURI());
        if (campos != null && !campos.isEmpty()) {
            body.put("campos", campos);
        }
        return ResponseEntity.status(status).body(body);
    }

    /** 404: el recurso pedido no existe. */
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(RecursoNoEncontradoException e, HttpServletRequest req) {
        return respuesta(HttpStatus.NOT_FOUND, e.getMessage(), req, null);
    }

    /** 400: regla de negocio no cumplida. */
    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<Map<String, Object>> reglaNegocio(ReglaNegocioException e, HttpServletRequest req) {
        return respuesta(HttpStatus.BAD_REQUEST, e.getMessage(), req, null);
    }

    /** 400: falló la validación de @Valid; indica qué campo y por qué. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacion(MethodArgumentNotValidException e, HttpServletRequest req) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(fe -> campos.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        return respuesta(HttpStatus.BAD_REQUEST, "Los datos enviados no son válidos", req, campos);
    }

    /** 400: una restricción de Bean Validation falló al guardar (validación de Hibernate). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> restriccion(ConstraintViolationException e, HttpServletRequest req) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getConstraintViolations()
                .forEach(v -> campos.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        return respuesta(HttpStatus.BAD_REQUEST, "Los datos enviados no son válidos", req, campos);
    }

    /** 400: el cuerpo no es un JSON válido o tiene un tipo de dato incorrecto. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> jsonInvalido(HttpMessageNotReadableException e, HttpServletRequest req) {
        return respuesta(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido o tiene tipos incorrectos", req, null);
    }

    /** 400: un parámetro de la URL tiene un tipo incorrecto (ej. /api/v1/x/abc). */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> tipoInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest req) {
        return respuesta(HttpStatus.BAD_REQUEST,
                "El parámetro '" + e.getName() + "' tiene un valor inválido: " + e.getValue(), req, null);
    }

    /** 409: dato duplicado o restricción de la base de datos. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> conflicto(DataIntegrityViolationException e, HttpServletRequest req) {
        return respuesta(HttpStatus.CONFLICT, "El registro viola una restricción de la base de datos (por ejemplo, un valor duplicado)", req, null);
    }

    /** Errores de otro microservicio llamado por Feign: se reenvía su 4xx y su mensaje; si no responde, 503. */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<Map<String, Object>> errorRemoto(FeignException e, HttpServletRequest req) {
        HttpStatus status = HttpStatus.resolve(e.status());
        if (status != null && status.is4xxClientError()) {
            String mensaje = "Error en un servicio relacionado";
            Matcher m = MENSAJE.matcher(e.contentUTF8());
            if (m.find()) {
                mensaje = m.group(1);
            } else if (status == HttpStatus.NOT_FOUND) {
                mensaje = "El recurso relacionado no existe";
            }
            return respuesta(status, mensaje, req, null);
        }
        log.error("Servicio relacionado no disponible: {}", e.getMessage());
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, "Un servicio relacionado no está disponible, intente más tarde", req, null);
    }

    /** 404: la ruta no existe. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> rutaNoExiste(NoResourceFoundException e, HttpServletRequest req) {
        return respuesta(HttpStatus.NOT_FOUND, "La ruta solicitada no existe", req, null);
    }

    /** 405: método HTTP no soportado en esa ruta. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> metodoNoSoportado(HttpRequestMethodNotSupportedException e, HttpServletRequest req) {
        return respuesta(HttpStatus.METHOD_NOT_ALLOWED, "Método " + e.getMethod() + " no soportado en esta ruta", req, null);
    }

    /** 500: cualquier otro error. No expone detalles internos al cliente. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> general(Exception e, HttpServletRequest req) {
        log.error("Error no controlado en {}", req.getRequestURI(), e);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor", req, null);
    }
}
