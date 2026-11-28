#!/usr/bin/env bash
# =====================================================================
#  Escala un servicio del stack hacia arriba o hacia abajo.
#
#  Uso:  ./scripts/swarm/scale.sh <servicio> <réplicas>
#  Ej.:  ./scripts/swarm/scale.sh ms-insumos 4
#        ./scripts/swarm/scale.sh ms-insumos 1
# =====================================================================
set -euo pipefail

STACK="${STACK:-medcore}"
SERVICIO="${1:?Indica el servicio, ej: ms-insumos}"
REPLICAS="${2:?Indica el número de réplicas, ej: 3}"

docker service scale "${STACK}_${SERVICIO}=${REPLICAS}"

echo
echo ">> Réplicas de ${STACK}_${SERVICIO} y nodo donde corre cada una:"
docker service ps "${STACK}_${SERVICIO}" --filter desired-state=running \
  --format 'table {{.Name}}\t{{.Node}}\t{{.CurrentState}}'
