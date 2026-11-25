#!/usr/bin/env bash
# =====================================================================
#  Prueba de carga simple contra el API Gateway, para demostrar que el
#  sistema sigue respondiendo mientras se escalan réplicas.
#
#  Uso:  MEDCORE_API_KEY=<clave> ./scripts/swarm/load-test.sh [peticiones] [ruta]
#  Ej.:  MEDCORE_API_KEY=abc123 ./scripts/swarm/load-test.sh 200 /api/v1/insumos
# =====================================================================
set -euo pipefail

TOTAL="${1:-100}"
RUTA="${2:-/api/v1/insumos}"
URL="${GATEWAY_URL:-http://localhost:8080}${RUTA}"
KEY="${MEDCORE_API_KEY:?Define MEDCORE_API_KEY}"

ok=0; err=0
inicio=$(date +%s)
for i in $(seq 1 "$TOTAL"); do
  code=$(curl -s -o /dev/null -w '%{http_code}' -H "X-API-KEY: $KEY" "$URL")
  if [ "$code" -ge 200 ] && [ "$code" -lt 300 ]; then ok=$((ok+1)); else err=$((err+1)); fi
  printf '\r%d/%d  OK=%d  ERROR=%d' "$i" "$TOTAL" "$ok" "$err"
done
fin=$(date +%s)
echo
echo "Tiempo total: $((fin-inicio)) s"

echo
echo "Sin API key (debe responder 401):"
curl -s -o /dev/null -w '%{http_code}\n' "$URL"
