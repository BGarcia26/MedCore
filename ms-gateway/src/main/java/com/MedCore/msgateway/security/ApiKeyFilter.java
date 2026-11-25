package com.MedCore.msgateway.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Protege el backend: toda petición externa que pase por el API Gateway debe
 * incluir el header {@code X-API-KEY} con la clave configurada en MEDCORE_API_KEY.
 *
 * - Si la clave no viene o es incorrecta  -> 401 Unauthorized.
 * - Si el gateway no tiene clave configurada -> 503 (falla cerrado: nunca deja pasar sin clave).
 * - Las rutas públicas (health check de Docker/Swarm) quedan excluidas.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-KEY";
    private static final Logger log = LoggerFactory.getLogger(ApiKeyFilter.class);

    private final byte[] apiKey;
    private final List<String> rutasPublicas;

    public ApiKeyFilter(
            @Value("${medcore.security.api-key:}") String apiKey,
            @Value("${medcore.security.public-paths:/actuator/health}") List<String> rutasPublicas) {
        this.apiKey = apiKey.getBytes(StandardCharsets.UTF_8);
        this.rutasPublicas = rutasPublicas;
        if (apiKey.isBlank()) {
            log.warn("MEDCORE_API_KEY no está configurada: el gateway rechazará todas las peticiones.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        // Las peticiones preflight de CORS no llevan headers personalizados.
        return HttpMethod.OPTIONS.matches(request.getMethod())
                || rutasPublicas.stream().anyMatch(uri::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        if (apiKey.length == 0) {
            responder(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "API key del gateway no configurada");
            return;
        }

        String recibida = request.getHeader(HEADER);
        // Comparación en tiempo constante para evitar ataques de timing.
        if (recibida == null || !MessageDigest.isEqual(apiKey, recibida.getBytes(StandardCharsets.UTF_8))) {
            log.info("Acceso denegado a {} {} desde {}", request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
            responder(response, HttpServletResponse.SC_UNAUTHORIZED, "Falta el header X-API-KEY o es inválido");
            return;
        }

        chain.doFilter(request, response);
    }

    private static void responder(HttpServletResponse response, int status, String mensaje) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status + ",\"error\":\"" + mensaje + "\"}");
    }
}
