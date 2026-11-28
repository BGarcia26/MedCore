#!/usr/bin/env bash
# =====================================================================
#  MedCore - Despliegue del stack en el clúster Swarm de EC2 (vía SSH)
#
#  1. Espera a que ambos nodos tengan Docker listo.
#  2. Inicializa el swarm en el manager y une el worker (si aún no lo están).
#  3. Crea los Docker secrets (db_password, api_key) si no existen.
#  4. Copia docker-stack.yml y ejecuta "docker stack deploy" con las imágenes de GHCR.
#  5. Espera a que los servicios converjan y prueba el gateway.
#
#  Variables requeridas:
#    MANAGER_IP, MANAGER_PRIVATE_IP, WORKER_IP   (salida de ec2-swarm.sh)
#    SSH_KEY            ruta a labsuser.pem (AWS Academy > AWS Details > Download PEM)
#    REGISTRY           ej. ghcr.io/<owner>/medcore
#    DB_PASSWORD, MEDCORE_API_KEY
#  Opcionales:
#    TAG (latest), GHCR_USER + GHCR_TOKEN (si las imágenes son privadas), SQS_QUEUE_URL
# =====================================================================
set -euo pipefail

: "${MANAGER_IP:?}" "${MANAGER_PRIVATE_IP:?}" "${WORKER_IP:?}" "${SSH_KEY:?}" "${REGISTRY:?}"
: "${DB_PASSWORD:?}" "${MEDCORE_API_KEY:?}"
TAG="${TAG:-latest}"
STACK=medcore
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"

SSH_OPTS=(-i "$SSH_KEY" -o StrictHostKeyChecking=accept-new -o ConnectTimeout=10 -o ServerAliveInterval=30)
en() { local host="$1"; shift; ssh "${SSH_OPTS[@]}" "ec2-user@$host" "$@"; }

# 1) Docker listo en ambos nodos (el user-data lo instala en el primer arranque)
for host in "$MANAGER_IP" "$WORKER_IP"; do
  echo ">> Esperando Docker en $host"
  for i in $(seq 1 40); do
    en "$host" 'docker info >/dev/null 2>&1' && break
    [ "$i" = 40 ] && { echo "Docker no respondió en $host"; exit 1; }
    sleep 10
  done
done

# 2) Swarm: manager + worker
if [ "$(en "$MANAGER_IP" "docker info --format '{{.Swarm.LocalNodeState}}'")" != "active" ]; then
  echo ">> docker swarm init en el manager"
  en "$MANAGER_IP" "docker swarm init --advertise-addr $MANAGER_PRIVATE_IP"
fi
if [ "$(en "$WORKER_IP" "docker info --format '{{.Swarm.LocalNodeState}}'")" != "active" ]; then
  echo ">> Uniendo el worker al swarm"
  TOKEN=$(en "$MANAGER_IP" 'docker swarm join-token -q worker')
  en "$WORKER_IP" "docker swarm join --token $TOKEN $MANAGER_PRIVATE_IP:2377"
fi
en "$MANAGER_IP" 'docker node ls'

# 3) Secrets (el valor viaja por stdin, no queda en el historial ni en procesos)
for par in "db_password:$DB_PASSWORD" "api_key:$MEDCORE_API_KEY"; do
  nombre="${par%%:*}"; valor="${par#*:}"
  if ! en "$MANAGER_IP" "docker secret inspect $nombre >/dev/null 2>&1"; then
    printf '%s' "$valor" | en "$MANAGER_IP" "docker secret create $nombre -" >/dev/null
    echo ">> Secret $nombre creado"
  fi
done

# 4) Desplegar
scp "${SSH_OPTS[@]}" "$RAIZ/docker-stack.yml" "ec2-user@$MANAGER_IP:~/docker-stack.yml"
if [ -n "${GHCR_TOKEN:-}" ]; then
  printf '%s' "$GHCR_TOKEN" | en "$MANAGER_IP" "docker login ghcr.io -u ${GHCR_USER:-github} --password-stdin" >/dev/null
fi
echo ">> docker stack deploy ($REGISTRY:$TAG)"
# Las credenciales AWS de ms-insumos vienen del rol de la instancia (LabInstanceProfile).
en "$MANAGER_IP" "REGISTRY=$REGISTRY TAG=$TAG SQS_QUEUE_URL='${SQS_QUEUE_URL:-}' AWS_REGION=${AWS_REGION:-us-east-1} \
  docker stack deploy -c docker-stack.yml --with-registry-auth --resolve-image always $STACK"

# 5) Esperar convergencia y probar
echo ">> Esperando que todos los servicios tengan sus réplicas (máx. 10 min)"
for i in $(seq 1 60); do
  pendientes=$(en "$MANAGER_IP" "docker stack services $STACK --format '{{.Replicas}}'" | awk -F/ '$1!=$2' | wc -l)
  [ "$pendientes" -eq 0 ] && break
  sleep 10
done
en "$MANAGER_IP" "docker stack services $STACK"
en "$MANAGER_IP" "docker stack ps $STACK --filter desired-state=running --format 'table {{.Name}}\t{{.Node}}\t{{.CurrentState}}'"

GW="http://$MANAGER_IP:8080"
echo ">> Probando gateway $GW"
for i in $(seq 1 30); do
  codigo=$(curl -s -o /dev/null -w '%{http_code}' -H "X-API-KEY: $MEDCORE_API_KEY" "$GW/api/v1/insumos" || true)
  [ "$codigo" = 200 ] && break
  sleep 10
done
sin_key=$(curl -s -o /dev/null -w '%{http_code}' "$GW/api/v1/insumos" || true)
echo "   con API key -> $codigo   sin API key -> $sin_key"
[ "$codigo" = 200 ] && [ "$sin_key" = 401 ]

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "### Despliegue en Docker Swarm (EC2)"
    echo "- Gateway: $GW  (con API key: $codigo, sin API key: $sin_key)"
    echo "- Eureka: http://$MANAGER_IP:8761 — Visualizer: http://$MANAGER_IP:8090"
    echo '```'
    en "$MANAGER_IP" "docker stack services $STACK"
    echo '```'
  } >> "$GITHUB_STEP_SUMMARY"
fi
