#!/usr/bin/env bash
# =====================================================================
#  MedCore - Provisión de servicios en AWS (infraestructura como código)
#
#  Crea/actualiza de forma IDEMPOTENTE (se puede ejecutar N veces):
#   0. Clúster Docker Swarm en EC2 (ver ec2-swarm.sh)
#   1. Cola SQS de alertas de stock + cola de mensajes fallidos (DLQ)
#   2. Tópico SNS para notificar alertas por correo
#   3. Función Lambda consumidora (Java 21) + disparador SQS -> Lambda
#
#  Lo ejecuta el pipeline CI/CD (etapa "provision-aws") y también se
#  puede correr a mano con AWS CLI configurado:
#     AWS_REGION=us-east-1 ./infra/aws/provision.sh
#
#  Pensado para AWS Academy Learner Lab: no crea roles IAM (no está
#  permitido); los recursos que necesiten rol usan el "LabRole" existente.
# =====================================================================
set -euo pipefail

export AWS_REGION="${AWS_REGION:-us-east-1}"
export AWS_DEFAULT_REGION="$AWS_REGION"
export AWS_PAGER=""

QUEUE_NAME="${QUEUE_NAME:-medcore-alertas-stock}"
DLQ_NAME="${QUEUE_NAME}-dlq"
TOPIC_NAME="${TOPIC_NAME:-medcore-alertas}"
FUNCTION_NAME="${FUNCTION_NAME:-medcore-procesar-alerta}"
LAMBDA_JAR="${LAMBDA_JAR:-serverless/procesar-alerta/target/procesar-alerta.jar}"
# Opcionales (para la Lambda):
#   GATEWAY_URL      URL pública del API Gateway de MedCore
#   MEDCORE_API_KEY  clave X-API-KEY del gateway
#   ALERT_EMAIL      correo que recibirá las alertas vía SNS

# Escribe en el resumen del pipeline si corre en GitHub Actions.
resumen() { echo "$1"; [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "$1" >> "$GITHUB_STEP_SUMMARY" || true; }

echo ">> Cuenta AWS:"
aws sts get-caller-identity --query '{Cuenta:Account,Identidad:Arn}' --output table

# ---------------------------------------------------------------------
# 0. Clúster Docker Swarm en EC2 (manager con Elastic IP + worker)
# ---------------------------------------------------------------------
if [ "${PROVISION_EC2:-true}" = "true" ]; then
  # shellcheck source=ec2-swarm.sh
  source "$(dirname "$0")/ec2-swarm.sh"
  # La Lambda registra las alertas en el gateway que corre en el manager.
  GATEWAY_URL="${GATEWAY_URL:-http://$MANAGER_IP:8080}"
fi

# ---------------------------------------------------------------------
# 1. Colas SQS
# ---------------------------------------------------------------------
echo ">> Creando cola DLQ: $DLQ_NAME"
DLQ_URL=$(aws sqs create-queue --queue-name "$DLQ_NAME" \
  --attributes MessageRetentionPeriod=1209600 \
  --query QueueUrl --output text)
DLQ_ARN=$(aws sqs get-queue-attributes --queue-url "$DLQ_URL" \
  --attribute-names QueueArn --query 'Attributes.QueueArn' --output text)

echo ">> Creando cola principal: $QUEUE_NAME"
# - VisibilityTimeout 60s: tiempo que un consumidor tiene para procesar un mensaje.
# - ReceiveMessageWaitTimeSeconds 20: long polling (menos llamadas vacías, menor costo).
# - RedrivePolicy: tras 3 intentos fallidos el mensaje pasa a la DLQ para revisión.
REDRIVE=$(printf '{"deadLetterTargetArn":"%s","maxReceiveCount":"3"}' "$DLQ_ARN")
ATTRS=$(printf '{"VisibilityTimeout":"60","MessageRetentionPeriod":"345600","ReceiveMessageWaitTimeSeconds":"20","RedrivePolicy":%s}' \
  "$(printf '%s' "$REDRIVE" | sed 's/"/\\"/g; s/^/"/; s/$/"/')")

QUEUE_URL=$(aws sqs get-queue-url --queue-name "$QUEUE_NAME" --query QueueUrl --output text 2>/dev/null || true)
if [ -z "$QUEUE_URL" ] || [ "$QUEUE_URL" = "None" ]; then
  QUEUE_URL=$(aws sqs create-queue --queue-name "$QUEUE_NAME" --attributes "$ATTRS" --query QueueUrl --output text)
  echo "   creada."
else
  aws sqs set-queue-attributes --queue-url "$QUEUE_URL" --attributes "$ATTRS"
  echo "   ya existía: atributos actualizados."
fi
QUEUE_ARN=$(aws sqs get-queue-attributes --queue-url "$QUEUE_URL" \
  --attribute-names QueueArn --query 'Attributes.QueueArn' --output text)

resumen "### Recursos AWS provisionados"
# ---------------------------------------------------------------------
# 2. Tópico SNS para notificar por correo
# ---------------------------------------------------------------------
echo ">> Creando tópico SNS: $TOPIC_NAME"
TOPIC_ARN=$(aws sns create-topic --name "$TOPIC_NAME" --query TopicArn --output text)
if [ -n "${ALERT_EMAIL:-}" ]; then
  ya=$(aws sns list-subscriptions-by-topic --topic-arn "$TOPIC_ARN" \
        --query "Subscriptions[?Endpoint=='$ALERT_EMAIL'] | length(@)" --output text)
  if [ "$ya" = "0" ]; then
    aws sns subscribe --topic-arn "$TOPIC_ARN" --protocol email --notification-endpoint "$ALERT_EMAIL" >/dev/null
    echo "   suscripción enviada a $ALERT_EMAIL (hay que confirmarla desde el correo)."
  fi
fi

# ---------------------------------------------------------------------
# 3. Función Lambda consumidora + disparador SQS
# ---------------------------------------------------------------------
if [ -f "$LAMBDA_JAR" ]; then
  CUENTA=$(aws sts get-caller-identity --query Account --output text)
  ROLE_ARN="${LAMBDA_ROLE_ARN:-arn:aws:iam::${CUENTA}:role/LabRole}"

  # Variables de entorno de la función (JSON para soportar caracteres especiales)
  ENV_FILE=$(mktemp)
  printf '{"Variables":{"GATEWAY_URL":"%s","MEDCORE_API_KEY":"%s","SNS_TOPIC_ARN":"%s"}}' \
    "${GATEWAY_URL:-}" "${MEDCORE_API_KEY:-}" "$TOPIC_ARN" > "$ENV_FILE"

  if aws lambda get-function --function-name "$FUNCTION_NAME" >/dev/null 2>&1; then
    echo ">> Actualizando código de la Lambda $FUNCTION_NAME"
    aws lambda update-function-code --function-name "$FUNCTION_NAME" \
      --zip-file "fileb://$LAMBDA_JAR" --query 'LastModified' --output text
    aws lambda wait function-updated --function-name "$FUNCTION_NAME"
    aws lambda update-function-configuration --function-name "$FUNCTION_NAME" \
      --environment "file://$ENV_FILE" --timeout 30 --memory-size 512 --query 'LastModified' --output text >/dev/null
  else
    echo ">> Creando Lambda $FUNCTION_NAME (rol $ROLE_ARN)"
    aws lambda create-function --function-name "$FUNCTION_NAME" \
      --runtime java21 --architectures x86_64 \
      --handler com.medcore.lambda.ProcesarAlertaHandler::handleRequest \
      --role "$ROLE_ARN" --zip-file "fileb://$LAMBDA_JAR" \
      --timeout 30 --memory-size 512 \
      --environment "file://$ENV_FILE" \
      --description "MedCore: consume medcore-alertas-stock y registra alertas" \
      --query 'FunctionArn' --output text
  fi
  aws lambda wait function-updated --function-name "$FUNCTION_NAME"
  rm -f "$ENV_FILE"

  # Disparador: SQS -> Lambda (lotes de hasta 5, reintento por mensaje)
  MAPPING=$(aws lambda list-event-source-mappings --function-name "$FUNCTION_NAME" \
    --event-source-arn "$QUEUE_ARN" --query 'EventSourceMappings[0].UUID' --output text)
  if [ -z "$MAPPING" ] || [ "$MAPPING" = "None" ]; then
    echo ">> Conectando la cola $QUEUE_NAME a la Lambda"
    aws lambda create-event-source-mapping --function-name "$FUNCTION_NAME" \
      --event-source-arn "$QUEUE_ARN" --batch-size 5 \
      --function-response-types ReportBatchItemFailures \
      --query 'UUID' --output text
  else
    echo ">> Disparador SQS -> Lambda ya existe ($MAPPING)"
    # Al cerrar y reabrir la sesión del Learner Lab el disparador puede quedar deshabilitado
    # (los mensajes se acumulan en la cola y nadie los consume): se reactiva en cada despliegue.
    ESTADO=$(aws lambda get-event-source-mapping --uuid "$MAPPING" --query 'State' --output text)
    if [ "$ESTADO" = "Disabled" ] || [ "$ESTADO" = "Disabling" ]; then
      echo ">> El disparador estaba $ESTADO: reactivándolo"
      [ "$ESTADO" = "Disabling" ] && sleep 20
      aws lambda update-event-source-mapping --uuid "$MAPPING" --enabled --query 'State' --output text
    fi
  fi

  # Si la función quedó con concurrencia reservada 0 queda "apagada": se quita ese límite.
  RESERVADA=$(aws lambda get-function-concurrency --function-name "$FUNCTION_NAME" \
    --query 'ReservedConcurrentExecutions' --output text 2>/dev/null || echo None)
  if [ "$RESERVADA" = "0" ]; then
    echo ">> La Lambda tenía concurrencia reservada 0: se elimina el límite"
    aws lambda delete-function-concurrency --function-name "$FUNCTION_NAME"
  fi

  # Estado final del disparador (queda en el resumen del pipeline como evidencia).
  MAPPING=$(aws lambda list-event-source-mappings --function-name "$FUNCTION_NAME" \
    --event-source-arn "$QUEUE_ARN" --query 'EventSourceMappings[0].UUID' --output text)
  for i in $(seq 1 12); do
    ESTADO=$(aws lambda get-event-source-mapping --uuid "$MAPPING" --query 'State' --output text)
    [ "$ESTADO" = "Enabled" ] && break
    sleep 5
  done
  ULTIMO=$(aws lambda get-event-source-mapping --uuid "$MAPPING" --query 'LastProcessingResult' --output text)
  PENDIENTES=$(aws sqs get-queue-attributes --queue-url "$QUEUE_URL" \
    --attribute-names ApproximateNumberOfMessages --query 'Attributes.ApproximateNumberOfMessages' --output text)
  echo ">> Disparador SQS -> Lambda: $ESTADO (último resultado: $ULTIMO). Mensajes en cola: $PENDIENTES"
  if [ "$ESTADO" != "Enabled" ]; then
    echo "::error::El disparador SQS -> Lambda quedó en estado $ESTADO"
    exit 1
  fi
  FUNCTION_ARN=$(aws lambda get-function --function-name "$FUNCTION_NAME" --query 'Configuration.FunctionArn' --output text)
else
  echo ">> (sin $LAMBDA_JAR: se omite la Lambda. Compílala con: cd serverless/procesar-alerta && ./mvnw package)"
  FUNCTION_ARN="(no desplegada)"
fi

resumen "| Recurso | Identificador |"
resumen "|---|---|"
resumen "| Cola SQS | \`$QUEUE_URL\` |"
resumen "| DLQ | \`$DLQ_URL\` |"
resumen "| Tópico SNS | \`$TOPIC_ARN\` |"
resumen "| Lambda | \`$FUNCTION_ARN\` |"
resumen "| Disparador SQS → Lambda | ${ESTADO:-?} (último resultado: ${ULTIMO:-?}) |"
resumen "| Swarm manager (gateway) | \`http://${MANAGER_IP:-?}:8080\` |"
resumen "| Swarm worker | \`${WORKER_IP:-?}\` |"

# Exporta valores para etapas siguientes del pipeline.
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  {
    echo "queue_url=$QUEUE_URL"
    echo "queue_arn=$QUEUE_ARN"
  } >> "$GITHUB_OUTPUT"
else
  # Ejecución manual: deja los valores listos para "source" antes de deploy-swarm.sh
  SALIDA="$(dirname "$0")/.outputs.env"
  {
    echo "export SQS_QUEUE_URL='$QUEUE_URL'"
    echo "export MANAGER_IP='${MANAGER_IP:-}' MANAGER_PRIVATE_IP='${MANAGER_PRIVATE_IP:-}' WORKER_IP='${WORKER_IP:-}'"
  } > "$SALIDA"
  echo ">> Valores guardados en $SALIDA (usar: source $SALIDA)"
fi
