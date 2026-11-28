package com.MedCore.msinsumos.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * Publica el evento en AWS SQS. Si SQS falla, el error se registra pero NO se
 * revierte la actualización de stock: la alerta es un efecto secundario asíncrono.
 */
public class SqsAlertaStockPublisher implements AlertaStockPublisher {

    private static final Logger log = LoggerFactory.getLogger(SqsAlertaStockPublisher.class);

    private final SqsClient sqs;
    private final String queueUrl;
    private final JsonMapper json;

    public SqsAlertaStockPublisher(SqsClient sqs, String queueUrl, JsonMapper json) {
        this.sqs = sqs;
        this.queueUrl = queueUrl;
        this.json = json;
    }

    @Override
    public void publicar(EventoStockBajo evento) {
        try {
            SendMessageResponse resp = sqs.sendMessage(SendMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .messageBody(json.writeValueAsString(evento))
                    .messageAttributes(Map.of("tipo", MessageAttributeValue.builder()
                            .dataType("String").stringValue(evento.tipo()).build()))
                    .build());
            log.info("Evento {} del insumo {} publicado en SQS (messageId={})",
                    evento.tipo(), evento.idInsumo(), resp.messageId());
        } catch (RuntimeException e) {
            log.error("No se pudo publicar el evento de stock bajo del insumo {} en SQS: {}",
                    evento.idInsumo(), e.getMessage());
        }
    }
}
