#!/usr/bin/env bash
# =====================================================================
#  MedCore - Provisión de servicios en AWS (infraestructura como código)
#
#  Crea/actualiza de forma IDEMPOTENTE (se puede ejecutar N veces):
#   1. Cola SQS de alertas de stock + cola de mensajes fallidos (DLQ)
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

# Escribe en el resumen del pipeline si corre en GitHub Actions.
resumen() { echo "$1"; [ -n "${GITHUB_STEP_SUMMARY:-}" ] && echo "$1" >> "$GITHUB_STEP_SUMMARY" || true; }

echo ">> Cuenta AWS:"
aws sts get-caller-identity --query '{Cuenta:Account,Identidad:Arn}' --output table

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
resumen "| Recurso | Identificador |"
resumen "|---|---|"
resumen "| Cola SQS | \`$QUEUE_URL\` |"
resumen "| DLQ | \`$DLQ_URL\` |"

# Exporta valores para etapas siguientes del pipeline.
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  {
    echo "queue_url=$QUEUE_URL"
    echo "queue_arn=$QUEUE_ARN"
  } >> "$GITHUB_OUTPUT"
fi
