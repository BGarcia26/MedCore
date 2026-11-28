package com.MedCore.msinsumos.config;

import com.MedCore.msinsumos.event.AlertaStockPublisher;
import com.MedCore.msinsumos.event.SqsAlertaStockPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Configura el productor de eventos de stock bajo.
 *
 * - Con SQS_QUEUE_URL definida: publica en AWS SQS. Las credenciales se toman de la
 *   cadena por defecto de AWS (variables AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY,
 *   AWS_SESSION_TOKEN o el rol de la máquina).
 * - Sin SQS_QUEUE_URL (tests, desarrollo local): solo deja el evento en el log.
 */
@Configuration
public class SqsConfig {

    private static final Logger log = LoggerFactory.getLogger(SqsConfig.class);

    @Bean
    public AlertaStockPublisher alertaStockPublisher(
            @Value("${medcore.sqs.queue-url:}") String queueUrl,
            @Value("${medcore.sqs.region:us-east-1}") String region,
            JsonMapper json) {

        if (queueUrl.isBlank()) {
            log.warn("SQS_QUEUE_URL no configurada: los eventos de stock bajo solo se registran en el log.");
            return evento -> log.info("[SIN SQS] Evento de stock bajo: {}", evento);
        }

        SqsClient sqs = SqsClient.builder()
                .region(Region.of(region))
                .httpClientBuilder(UrlConnectionHttpClient.builder())
                .build();
        log.info("Eventos de stock bajo se publicarán en {}", queueUrl);
        return new SqsAlertaStockPublisher(sqs, queueUrl, json);
    }
}
