#!/usr/bin/env bash
# =====================================================================
#  MedCore - Infraestructura del clúster Docker Swarm en AWS EC2
#
#  Crea/actualiza de forma IDEMPOTENTE:
#   - Security group "medcore-swarm-sg"
#       * 22   SSH (despliegue desde el pipeline)
#       * 8080 API Gateway (único punto de entrada a la API)
#       * 8761 panel de Eureka / 8090 visualizer (monitoreo para la demo)
#       * 2377/tcp, 7946/tcp+udp, 4789/udp solo entre nodos del clúster
#   - EC2 manager (t3.large) + EC2 worker (t3.medium), Amazon Linux 2023 con Docker
#   - Elastic IP en el manager: URL pública estable para la Lambda y la demo
#
#  Requisitos AWS Academy Learner Lab:
#   - Key pair "vockey" (la llave privada es labsuser.pem en AWS Details)
#   - Instance profile "LabInstanceProfile" (rol LabRole): da credenciales a
#     los contenedores para publicar en SQS sin escribir claves en ningún archivo.
#
#  Uso:  AWS_REGION=us-east-1 ./infra/aws/ec2-swarm.sh
# =====================================================================
set -euo pipefail

export AWS_REGION="${AWS_REGION:-us-east-1}"
export AWS_DEFAULT_REGION="$AWS_REGION"
export AWS_PAGER=""

SG_NAME="medcore-swarm-sg"
KEY_NAME="${KEY_NAME:-vockey}"
PROFILE="${INSTANCE_PROFILE:-LabInstanceProfile}"
MANAGER_TYPE="${MANAGER_TYPE:-t3.large}"
WORKER_TYPE="${WORKER_TYPE:-t3.medium}"

# Instala Docker al primer arranque de cada nodo.
USER_DATA='#!/bin/bash
dnf install -y docker
systemctl enable --now docker
usermod -aG docker ec2-user'

# ---------------------------------------------------------------------
# Security group
# ---------------------------------------------------------------------
VPC_ID=$(aws ec2 describe-vpcs --filters Name=isDefault,Values=true --query 'Vpcs[0].VpcId' --output text)
SG_ID=$(aws ec2 describe-security-groups --filters Name=group-name,Values="$SG_NAME" Name=vpc-id,Values="$VPC_ID" \
  --query 'SecurityGroups[0].GroupId' --output text)
if [ "$SG_ID" = "None" ]; then
  echo ">> Creando security group $SG_NAME"
  SG_ID=$(aws ec2 create-security-group --group-name "$SG_NAME" --vpc-id "$VPC_ID" \
    --description "MedCore Docker Swarm" --query GroupId --output text)
  publico() { aws ec2 authorize-security-group-ingress --group-id "$SG_ID" --protocol tcp --port "$1" --cidr 0.0.0.0/0 >/dev/null; }
  interno() { aws ec2 authorize-security-group-ingress --group-id "$SG_ID" --protocol "$1" --port "$2" --source-group "$SG_ID" >/dev/null; }
  publico 22; publico 8080; publico 8761; publico 8090
  interno tcp 2377; interno tcp 7946; interno udp 7946; interno udp 4789
else
  echo ">> Security group $SG_NAME ya existe ($SG_ID)"
fi

# ---------------------------------------------------------------------
# Instancias
# ---------------------------------------------------------------------
AMI=$(aws ssm get-parameter --name /aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-x86_64 \
  --query Parameter.Value --output text)

asegurar_instancia() {
  local nombre="$1" tipo="$2" id estado
  read -r id estado < <(aws ec2 describe-instances \
    --filters Name=tag:Name,Values="$nombre" Name=instance-state-name,Values=pending,running,stopping,stopped \
    --query 'Reservations[0].Instances[0].[InstanceId,State.Name]' --output text)
  if [ "$id" = "None" ] || [ -z "$id" ]; then
    echo ">> Creando $nombre ($tipo)" >&2
    id=$(aws ec2 run-instances --image-id "$AMI" --instance-type "$tipo" --key-name "$KEY_NAME" \
      --security-group-ids "$SG_ID" --iam-instance-profile Name="$PROFILE" \
      --user-data "$USER_DATA" \
      --block-device-mappings 'DeviceName=/dev/xvda,Ebs={VolumeSize=30,VolumeType=gp3}' \
      --metadata-options 'HttpTokens=required,HttpPutResponseHopLimit=2' \
      --tag-specifications "ResourceType=instance,Tags=[{Key=Name,Value=$nombre},{Key=Proyecto,Value=MedCore}]" \
      --query 'Instances[0].InstanceId' --output text)
  elif [ "$estado" = "stopped" ] || [ "$estado" = "stopping" ]; then
    echo ">> Iniciando $nombre ($id), estaba $estado" >&2
    aws ec2 wait instance-stopped --instance-ids "$id"
    aws ec2 start-instances --instance-ids "$id" >/dev/null
  else
    echo ">> $nombre ya existe ($id, $estado)" >&2
  fi
  echo "$id"
}
# HttpPutResponseHopLimit=2: permite que los CONTENEDORES lean las credenciales del
# rol de la instancia (IMDSv2), así ms-insumos publica en SQS sin claves estáticas.

MANAGER_ID=$(asegurar_instancia medcore-swarm-manager "$MANAGER_TYPE")
WORKER_ID=$(asegurar_instancia medcore-swarm-worker "$WORKER_TYPE")
aws ec2 wait instance-running --instance-ids "$MANAGER_ID" "$WORKER_ID"

# ---------------------------------------------------------------------
# Elastic IP del manager
# ---------------------------------------------------------------------
ALLOC_ID=$(aws ec2 describe-addresses --filters Name=tag:Name,Values=medcore-gateway \
  --query 'Addresses[0].AllocationId' --output text)
if [ "$ALLOC_ID" = "None" ]; then
  echo ">> Reservando Elastic IP"
  ALLOC_ID=$(aws ec2 allocate-address --domain vpc \
    --tag-specifications 'ResourceType=elastic-ip,Tags=[{Key=Name,Value=medcore-gateway}]' \
    --query AllocationId --output text)
fi
aws ec2 associate-address --allocation-id "$ALLOC_ID" --instance-id "$MANAGER_ID" --allow-reassociation >/dev/null

MANAGER_IP=$(aws ec2 describe-addresses --allocation-ids "$ALLOC_ID" --query 'Addresses[0].PublicIp' --output text)
MANAGER_PRIVATE_IP=$(aws ec2 describe-instances --instance-ids "$MANAGER_ID" \
  --query 'Reservations[0].Instances[0].PrivateIpAddress' --output text)
WORKER_IP=$(aws ec2 describe-instances --instance-ids "$WORKER_ID" \
  --query 'Reservations[0].Instances[0].PublicIpAddress' --output text)

echo ">> Manager: $MANAGER_IP (privada $MANAGER_PRIVATE_IP)   Worker: $WORKER_IP"

export MANAGER_IP MANAGER_PRIVATE_IP WORKER_IP
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  {
    echo "manager_ip=$MANAGER_IP"
    echo "manager_private_ip=$MANAGER_PRIVATE_IP"
    echo "worker_ip=$WORKER_IP"
  } >> "$GITHUB_OUTPUT"
fi
