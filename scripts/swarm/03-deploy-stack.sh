#!/usr/bin/env bash
# =====================================================================
#  Despliega (o actualiza) el stack MedCore en el clúster Swarm.
#  Ejecutar en un nodo MANAGER.
#
#  Uso:  ./scripts/swarm/03-deploy-stack.sh
#        REGISTRY=docker.io/<usuario> TAG=v1 ./scripts/swarm/03-deploy-stack.sh
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")/../.."

STACK="${STACK:-medcore}"
export REGISTRY="${REGISTRY:-medcore}"
export TAG="${TAG:-latest}"

# --with-registry-auth: reenvía las credenciales del registry a los workers.
docker stack deploy -c docker-stack.yml --with-registry-auth "$STACK"

echo
echo ">> Servicios del stack (las réplicas tardan ~1-2 min en quedar 'healthy'):"
docker stack services "$STACK"
echo
echo "Gateway:     http://localhost:8080/api/v1/insumos   (header X-API-KEY)"
echo "Eureka:      http://localhost:8761"
echo "Visualizer:  http://localhost:8090"
