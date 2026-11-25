#!/usr/bin/env bash
# =====================================================================
#  Construye las imágenes de todos los microservicios.
#
#  Uso local (un solo nodo):     ./scripts/swarm/02-build-images.sh
#  Clúster con varios nodos:     REGISTRY=docker.io/<usuario> ./scripts/swarm/02-build-images.sh --push
#
#  Con varios nodos, los workers deben poder DESCARGAR las imágenes,
#  por eso se publican en un registry (Docker Hub o GHCR).
# =====================================================================
set -euo pipefail

cd "$(dirname "$0")/../.."

REGISTRY="${REGISTRY:-medcore}"
TAG="${TAG:-latest}"
PUSH="${1:-}"

SERVICIOS=(eureka ms-gateway ms-insumos ms-usuarios ms-categorias ms-lotes
           ms-movimientos ms-mermas ms-episodios ms-alertas ms-reportes)

for s in "${SERVICIOS[@]}"; do
  imagen="$REGISTRY/$s:$TAG"
  echo ">> Construyendo $imagen"
  docker build -t "$imagen" "./$s"
  if [ "$PUSH" = "--push" ]; then
    docker push "$imagen"
  fi
done

echo
docker images --filter "reference=$REGISTRY/*" --format 'table {{.Repository}}\t{{.Tag}}\t{{.Size}}'
