package com.medcore.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.sns.SnsClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Función Lambda "medcore-procesar-alerta" (consumidor de la cola SQS).
 *
 * Flujo:  ms-insumos --(evento STOCK_BAJO)--> SQS medcore-alertas-stock --> esta Lambda
 *           1. Registra la alerta en ms-alertas a través del API Gateway (POST /api/v1/alertas).
 *           2. Notifica al equipo de bodega por correo usando SNS (opcional).
 *
 * Usa "partial batch response": si un mensaje falla solo ese se reintenta; los demás
 * del lote se eliminan de la cola. Tras 3 intentos fallidos SQS lo mueve a la DLQ.
 *
 * Variables de entorno:
 *   GATEWAY_URL      URL pública del API Gateway de MedCore (sin "/" final)
 *   MEDCORE_API_KEY  clave que exige el gateway en el header X-API-KEY
 *   SNS_TOPIC_ARN    (opcional) tópico SNS para notificar por correo
 */
public class ProcesarAlertaHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http;
    private final Notificador notificador;
    private final String gatewayUrl;
    private final String apiKey;

    /** Constructor usado por AWS Lambda (se ejecuta una vez por contenedor: reutiliza conexiones). */
    public ProcesarAlertaHandler() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
             Notificador.desdeEntorno(System.getenv("SNS_TOPIC_ARN")),
             System.getenv("GATEWAY_URL"),
             System.getenv("MEDCORE_API_KEY"));
    }

    ProcesarAlertaHandler(HttpClient http, Notificador notificador, String gatewayUrl, String apiKey) {
        this.http = http;
        this.notificador = notificador;
        this.gatewayUrl = gatewayUrl == null ? "" : gatewayUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey;
    }

    @Override
    public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
        LambdaLogger log = context.getLogger();
        List<SQSBatchResponse.BatchItemFailure> fallidos = new ArrayList<>();

        for (SQSEvent.SQSMessage msg : event.getRecords()) {
            try {
                procesar(msg.getBody(), log);
            } catch (Exception e) {
                log.log("ERROR procesando mensaje " + msg.getMessageId() + ": " + e.getMessage());
                fallidos.add(new SQSBatchResponse.BatchItemFailure(msg.getMessageId()));
            }
        }
        log.log("Lote procesado: " + event.getRecords().size() + " mensajes, " + fallidos.size() + " fallidos");
        return new SQSBatchResponse(fallidos);
    }

    void procesar(String body, LambdaLogger log) throws Exception {
        JsonNode evento = JSON.readTree(body);
        if (!"STOCK_BAJO".equals(evento.path("tipo").asText())) {
            log.log("Evento ignorado (tipo desconocido): " + body);
            return;
        }

        long idInsumo = evento.path("idInsumo").asLong();
        String mensaje = String.format("Stock bajo: '%s' tiene %d unidades (mínimo %d).",
                evento.path("nombre").asText(), evento.path("stockActual").asInt(),
                evento.path("stockMinimo").asInt());
        String prioridad = evento.path("nivelPrioridad").asText("MEDIA");

        // 1) Registrar la alerta en el microservicio ms-alertas, pasando por el API Gateway
        if (!gatewayUrl.isBlank()) {
            String alerta = JSON.writeValueAsString(Map.of(
                    "idInsumo", idInsumo, "mensaje", mensaje, "nivelPrioridad", prioridad));
            HttpRequest req = HttpRequest.newBuilder(URI.create(gatewayUrl + "/api/v1/alertas"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json")
                    .header("X-API-KEY", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(alerta))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 300) {
                // Lanza excepción -> el mensaje vuelve a la cola y se reintenta
                throw new IllegalStateException("ms-alertas respondió " + resp.statusCode() + ": " + resp.body());
            }
            log.log("Alerta registrada en ms-alertas: " + resp.body());
        } else {
            log.log("GATEWAY_URL no configurada: no se registra en ms-alertas");
        }

        // 2) Notificar por correo (SNS)
        notificador.notificar("[MedCore] Alerta " + prioridad + " - insumo " + idInsumo, mensaje);
        log.log("Procesado: " + mensaje);
    }

    /** Envío de notificaciones (SNS en AWS; no-op si no hay tópico). */
    interface Notificador {
        void notificar(String asunto, String mensaje);

        static Notificador desdeEntorno(String topicArn) {
            if (topicArn == null || topicArn.isBlank()) {
                return (asunto, mensaje) -> { };
            }
            SnsClient sns = SnsClient.builder().httpClientBuilder(UrlConnectionHttpClient.builder()).build();
            return (asunto, mensaje) -> sns.publish(b -> b.topicArn(topicArn).subject(asunto).message(mensaje));
        }
    }
}
