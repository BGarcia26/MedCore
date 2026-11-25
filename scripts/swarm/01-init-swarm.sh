#!/usr/bin/env bash
# =====================================================================
#  Inicializa el clúster Docker Swarm (en el nodo MANAGER) y crea los
#  secrets que usa docker-stack.yml.
#
#  Uso:  ./scripts/swarm/01-init-swarm.sh [IP_DEL_MANAGER]
#
#  Variables opcionales (si no se definen se generan al azar):
#    DB_PASSWORD      contraseña root de MySQL
#    MEDCORE_API_KEY  clave que exige el API Gateway en el header X-API-KEY
# =====================================================================
set -euo pipefail

ADVERTISE_ADDR="${1:-}"

# Clave aleatoria de 24 caracteres (head primero para evitar SIGPIPE con pipefail).
random() { head -c 64 /dev/urandom | base64 | LC_ALL=C tr -dc 'A-Za-z0-9' | cut -c1-24; }

# 1) Iniciar el swarm si este nodo aún no pertenece a uno
estado=$(docker info --format '{{.Swarm.LocalNodeState}}')
if [ "$estado" != "active" ]; then
  echo ">> Inicializando Docker Swarm..."
  if [ -n "$ADVERTISE_ADDR" ]; then
    docker swarm init --advertise-addr "$ADVERTISE_ADDR"
  else
    docker swarm init
  fi
else
  echo ">> Este nodo ya es parte de un swarm."
fi

# 2) Crear secrets (se guardan cifrados en el Raft log del clúster)
crear_secret() {
  local nombre="$1" valor="$2"
  if docker secret inspect "$nombre" >/dev/null 2>&1; then
    echo ">> Secret '$nombre' ya existe (no se modifica)."
  else
    printf '%s' "$valor" | docker secret create "$nombre" - >/dev/null
    echo ">> Secret '$nombre' creado."
    return 0
  fi
  return 1
}

DB_PASSWORD="${DB_PASSWORD:-$(random)}"
crear_secret db_password "$DB_PASSWORD" || true

MEDCORE_API_KEY="${MEDCORE_API_KEY:-$(random)}"
if crear_secret api_key "$MEDCORE_API_KEY"; then
  echo
  echo "   API key del gateway (guárdala para Postman, no se vuelve a mostrar):"
  echo "   X-API-KEY: $MEDCORE_API_KEY"
fi

# 3) Mostrar cómo unir más nodos
echo
echo "================= Agregar nodos al clúster ================="
echo "Ejecuta en cada nodo WORKER:"
docker swarm join-token worker | grep 'docker swarm join'
echo
echo "Ejecuta en cada nodo MANAGER adicional (usar 3 o 5 managers para tolerar fallas):"
docker swarm join-token manager | grep 'docker swarm join'
echo "============================================================"
echo
docker node ls
