package com.medcore.lambda;

import com.amazonaws.services.lambda.runtime.ClientContext;
import com.amazonaws.services.lambda.runtime.CognitoIdentity;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prueba la Lambda contra un "gateway" falso levantado en un puerto local. */
class ProcesarAlertaHandlerTest {

    private HttpServer gateway;
    private final List<String> cuerposRecibidos = new ArrayList<>();
    private final List<String> apiKeysRecibidas = new ArrayList<>();
    private final List<String> notificaciones = new ArrayList<>();
    private final AtomicInteger statusRespuesta = new AtomicInteger(200);

    @BeforeEach
    void iniciarGateway() throws Exception {
        gateway = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        gateway.createContext("/api/v1/alertas", ex -> {
            cuerposRecibidos.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            apiKeysRecibidas.add(ex.getRequestHeaders().getFirst("X-API-KEY"));
            byte[] r = "{\"idAlerta\":1}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(statusRespuesta.get(), r.length);
            ex.getResponseBody().write(r);
            ex.close();
        });
        gateway.start();
    }

    @AfterEach
    void detener() {
        gateway.stop(0);
    }

    private ProcesarAlertaHandler handler() {
        return new ProcesarAlertaHandler(HttpClient.newHttpClient(),
                (asunto, msg) -> notificaciones.add(asunto + " | " + msg),
                "http://127.0.0.1:" + gateway.getAddress().getPort() + "/", "clave-test");
    }

    private static SQSEvent evento(String... cuerpos) {
        List<SQSEvent.SQSMessage> msgs = new ArrayList<>();
        int i = 0;
        for (String c : cuerpos) {
            SQSEvent.SQSMessage m = new SQSEvent.SQSMessage();
            m.setMessageId("msg-" + (i++));
            m.setBody(c);
            msgs.add(m);
        }
        SQSEvent e = new SQSEvent();
        e.setRecords(msgs);
        return e;
    }

    private static final String STOCK_BAJO = """
            {"tipo":"STOCK_BAJO","idInsumo":7,"nombre":"Guantes nitrilo","stockActual":5,
             "stockMinimo":10,"nivelPrioridad":"ALTA","fecha":"2026-11-27T10:00:00Z","origen":"ms-insumos"}""";

    @Test
    void registraLaAlertaEnElGatewayConApiKeyYNotifica() {
        SQSBatchResponse r = handler().handleRequest(evento(STOCK_BAJO), new ContextoFalso());

        assertTrue(r.getBatchItemFailures().isEmpty());
        assertEquals(1, cuerposRecibidos.size());
        assertTrue(cuerposRecibidos.get(0).contains("\"idInsumo\":7"));
        assertTrue(cuerposRecibidos.get(0).contains("\"nivelPrioridad\":\"ALTA\""));
        assertEquals("clave-test", apiKeysRecibidas.get(0));
        assertEquals(1, notificaciones.size());
        assertTrue(notificaciones.get(0).contains("Guantes nitrilo"));
    }

    @Test
    void reportaComoFallidoSoloElMensajeQueFalla() {
        SQSBatchResponse r = handler().handleRequest(evento(STOCK_BAJO, "esto no es json"), new ContextoFalso());

        assertEquals(1, r.getBatchItemFailures().size());
        assertEquals("msg-1", r.getBatchItemFailures().get(0).getItemIdentifier());
    }

    @Test
    void siElGatewayFallaElMensajeSeReintenta() {
        statusRespuesta.set(503);
        SQSBatchResponse r = handler().handleRequest(evento(STOCK_BAJO), new ContextoFalso());

        assertEquals(1, r.getBatchItemFailures().size());
        assertTrue(notificaciones.isEmpty(), "no debe notificar si no se pudo registrar");
    }

    @Test
    void ignoraEventosDeOtroTipo() {
        SQSBatchResponse r = handler().handleRequest(evento("{\"tipo\":\"OTRO\"}"), new ContextoFalso());

        assertTrue(r.getBatchItemFailures().isEmpty());
        assertTrue(cuerposRecibidos.isEmpty());
    }

    /** Contexto mínimo de Lambda para pruebas locales. */
    static class ContextoFalso implements Context {
        public String getAwsRequestId() { return "test"; }
        public String getLogGroupName() { return "test"; }
        public String getLogStreamName() { return "test"; }
        public String getFunctionName() { return "medcore-procesar-alerta"; }
        public String getFunctionVersion() { return "$LATEST"; }
        public String getInvokedFunctionArn() { return "arn:test"; }
        public CognitoIdentity getIdentity() { return null; }
        public ClientContext getClientContext() { return null; }
        public int getRemainingTimeInMillis() { return 30000; }
        public int getMemoryLimitInMB() { return 512; }
        public LambdaLogger getLogger() {
            return new LambdaLogger() {
                public void log(String m) { System.out.println(m); }
                public void log(byte[] m) { System.out.println(new String(m, StandardCharsets.UTF_8)); }
            };
        }
    }
}
