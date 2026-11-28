# Función serverless `medcore-procesar-alerta` (AWS Lambda, Java 21)

## Requerimiento funcional

Cuando el stock de un insumo médico cae al mínimo o por debajo, bodega debe quedar avisada **sin frenar la operación clínica** que provocó la salida de stock. Por eso el aviso es asíncrono:

```
Cliente ─► API Gateway ─► ms-movimientos ─(Feign)─► ms-insumos
                                                     │ stock cruza el mínimo
                                                     ▼  (productor)
                                        AWS SQS  medcore-alertas-stock ──(3 fallos)──► DLQ
                                                     │  (disparador)
                                                     ▼  (consumidor)
                                        AWS Lambda  medcore-procesar-alerta
                                           ├─► POST /api/v1/alertas  (API Gateway + X-API-KEY) ─► ms-alertas
                                           └─► SNS medcore-alertas ─► correo a bodega
```

- `ms-movimientos` registra la salida y responde enseguida. No espera a que se registre la alerta.
- Si `ms-alertas` está caído, el mensaje **no se pierde**: vuelve a la cola, se reintenta y, después de 3 intentos fallidos, pasa a la DLQ.
- La Lambda escala sola según la cantidad de mensajes en la cola, y solo cobra por ejecución.

## Buenas prácticas FaaS aplicadas

| Práctica | Implementación |
|---|---|
| Inicialización fuera del handler | `HttpClient` y `SnsClient` se crean en el constructor y se reutilizan entre invocaciones del mismo contenedor. |
| Reintento por mensaje | *Partial batch response* (`ReportBatchItemFailures`): si falla un mensaje de un lote, solo ese vuelve a la cola. |
| Idempotencia ante eventos desconocidos | Los mensajes con un `tipo` distinto de `STOCK_BAJO` se ignoran sin error, para no reintentarlos indefinidamente. |
| Configuración por entorno | `GATEWAY_URL`, `MEDCORE_API_KEY` y `SNS_TOPIC_ARN`, sin valores escritos en el código. |
| Timeouts acotados | 5 s para conectar y 20 s por petición. La función tiene un timeout de 30 s, menor que el *visibility timeout* de la cola (60 s). |
| Paquete liviano | Cliente HTTP `url-connection-client` (sin Netty ni Apache), en un jar único de ~8.5 MB. |

## Compilar y probar en local

```bash
cd serverless/procesar-alerta
./mvnw package          # ejecuta 4 tests y genera target/procesar-alerta.jar
```

Los tests levantan un gateway falso en un puerto local y verifican lo siguiente:
- La Lambda llama a `POST /api/v1/alertas` con el header `X-API-KEY` y envía la notificación.
- En un lote con un mensaje inválido, solo ese mensaje se reporta como fallido.
- Si el gateway responde 503, el mensaje se reintenta.
- Los eventos de otro tipo se ignoran.

## Desplegar

**Automático:** el pipeline CI/CD (etapa `provision-aws`) compila la función y ejecuta [`infra/aws/provision.sh`](../../infra/aws/provision.sh), que crea o actualiza:

1. La cola SQS `medcore-alertas-stock` y su DLQ.
2. El tópico SNS `medcore-alertas`, con suscripción a `ALERT_EMAIL` si está definida.
3. La función `medcore-procesar-alerta`: runtime `java21`, 512 MB, rol `LabRole` de AWS Academy.
4. El disparador SQS → Lambda: lotes de 5 mensajes, con `ReportBatchItemFailures`.

**Manual** (con AWS CLI y las credenciales del Learner Lab):

```bash
cd serverless/procesar-alerta && ./mvnw package && cd ../..
GATEWAY_URL=https://<url-publica-del-gateway> \
MEDCORE_API_KEY=<clave> \
ALERT_EMAIL=<correo> \
./infra/aws/provision.sh
```

## Probar en AWS

1. **Invocar la Lambda directamente** con un evento SQS de ejemplo:
   ```bash
   aws lambda invoke --function-name medcore-procesar-alerta \
     --cli-binary-format raw-in-base64-out \
     --payload file://serverless/procesar-alerta/events/sqs-stock-bajo.json respuesta.json
   cat respuesta.json          # {"batchItemFailures":[]} = OK
   ```
2. **Mandar un mensaje a la cola** para que SQS dispare la Lambda:
   ```bash
   URL=$(aws sqs get-queue-url --queue-name medcore-alertas-stock --query QueueUrl --output text)
   aws sqs send-message --queue-url "$URL" --message-body '{"tipo":"STOCK_BAJO","idInsumo":1,"nombre":"Guantes nitrilo","stockActual":5,"stockMinimo":10,"nivelPrioridad":"ALTA"}'
   ```
3. **Ver los logs** de la ejecución:
   ```bash
   aws logs tail /aws/lambda/medcore-procesar-alerta --since 10m --follow
   ```
4. **Flujo completo**: registrar una SALIDA que deje el insumo bajo su mínimo y consultar las alertas.
   ```bash
   curl -X POST -H "X-API-KEY: $KEY" -H 'Content-Type: application/json' \
     -d '{"idInsumo":1,"cantidad":45,"tipo":"SALIDA","motivo":"Pabellón 3"}' $GATEWAY/api/v1/movimientos
   curl -H "X-API-KEY: $KEY" $GATEWAY/api/v1/alertas
   ```
