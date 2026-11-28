#!/usr/bin/env bash
# Elimina el stack (los secrets, el volumen de la BD y el swarm se conservan).
set -euo pipefail
STACK="${STACK:-medcore}"
docker stack rm "$STACK"
echo ">> Para salir del swarm por completo:  docker swarm leave --force"
