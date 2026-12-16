#!/usr/bin/env bash
# Prueba del Circuit Breaker (Resilience4j) entre turnos-service e inventario-service.
# Apaga inventario-service con docker compose, verifica la degradación y la recuperación,
# y lo vuelve a encender al terminar (también si se interrumpe con Ctrl+C).
#
# Uso:   ./scripts/circuit-breaker-test.sh [URL_DEL_GATEWAY]     (por defecto http://localhost:8090)
# Requisitos: bash, curl, docker compose y el sistema levantado. Dura alrededor de 1 minuto.
# Código de salida: 0 si todo pasa, 1 si alguna comprobación falla, 2 si no puede ejecutarse.

GATEWAY="${1:-${GATEWAY:-http://localhost:8090}}"
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE=(docker compose --project-directory "$RAIZ")
FALLOS=0
TMP="$(mktemp)"
INVENTARIO_APAGADO=0

if [ -t 1 ]; then VERDE=$'\e[32m'; ROJO=$'\e[31m'; FIN=$'\e[0m'; else VERDE=''; ROJO=''; FIN=''; fi

limpiar() {
    rm -f "$TMP"
    if [ "$INVENTARIO_APAGADO" = "1" ]; then
        printf '\nRestableciendo inventario-service...\n'
        "${COMPOSE[@]}" start inventario-service >/dev/null 2>&1
    fi
}
trap limpiar EXIT

STATUS=''; TIEMPO=''; RESP=''
req() { # METODO RUTA [CUERPO]
    local args=(-s -o "$TMP" -w '%{http_code} %{time_total}' -X "$1" "$GATEWAY$2" -H "Authorization: Bearer $TOKEN")
    [ -n "${3:-}" ] && args+=(-H 'Content-Type: application/json' --data "$3")
    read -r STATUS TIEMPO < <(curl "${args[@]}" 2>/dev/null)
    RESP="$(cat "$TMP" 2>/dev/null)"
}
rapido() { awk -v t="$TIEMPO" 'BEGIN { exit !(t < 1.0) }'; }
verificar() { # DESCRIPCION 0|1
    if [ "$2" = "1" ]; then printf '%s[OK   ]%s %s\n' "$VERDE" "$FIN" "$1"
    else FALLOS=$((FALLOS + 1)); printf '%s[FALLO]%s %s\n' "$ROJO" "$FIN" "$1"; fi
}
si() { "$@" && echo 1 || echo 0; }

# --- preparación
TOKEN="$(curl -s -X POST "$GATEWAY/api/auth/login" -H 'Content-Type: application/json' \
    -d '{"username":"admin","password":"admin123"}' | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
[ -z "$TOKEN" ] && { echo "No se pudo iniciar sesión en $GATEWAY. ¿Está levantado el sistema?"; exit 2; }
"${COMPOSE[@]}" ps --status running --services 2>/dev/null | grep -qx inventario-service \
    || { echo "inventario-service no está en ejecución (docker compose)."; exit 2; }

# Turno confirmado y futuro donde registrar ventas de prueba (el del seed: #4)
req GET /api/turnos/4
[ "$STATUS" = "200" ] || { echo "No se encontró el turno 4 de los datos iniciales."; exit 2; }
VENTA='{"productoId":4,"cantidad":1}'

printf '== Con inventario disponible\n'
req POST /api/turnos/4/productos "$VENTA"
verificar "Venta normal -> $STATUS (esperado 201)" "$(si [ "$STATUS" = 201 ])"
req GET /api/turnos/4/productos
verificar "Consultar ventas del turno -> $STATUS (esperado 200)" "$(si [ "$STATUS" = 200 ])"

printf '\n== Se apaga inventario-service\n'
"${COMPOSE[@]}" stop inventario-service >/dev/null 2>&1
INVENTARIO_APAGADO=1

printf 'Intentos de venta hasta que el circuito se abre (cada fallo tarda ~2 s)...\n'
ABIERTO=0
for i in $(seq 1 10); do
    req POST /api/turnos/4/productos "$VENTA"
    printf '   venta %s -> %s en %ss\n' "$i" "$STATUS" "$TIEMPO"
    if [ "$STATUS" != "503" ]; then break; fi
    if [ "$i" -gt 5 ] && rapido; then ABIERTO=1; break; fi
done
verificar 'La venta responde 503 (servicio no disponible) y no 500' "$(si [ "$STATUS" = 503 ])"
verificar 'Con el circuito abierto la falla es inmediata (< 1 s)' "$ABIERTO"
verificar 'El mensaje explica que inventario no está disponible' \
    "$(si grep -q 'no está disponible' <<<"$RESP")"

req GET /api/turnos/4/productos
verificar "Consultar ventas con inventario caído -> $STATUS (esperado 503, no una lista vacía)" \
    "$(si [ "$STATUS" = 503 ])"
req GET /api/turnos/4
verificar "El resto del servicio de turnos sigue funcionando -> $STATUS (esperado 200)" "$(si [ "$STATUS" = 200 ])"

printf '\n== Se restablece inventario-service\n'
"${COMPOSE[@]}" start inventario-service >/dev/null 2>&1
INVENTARIO_APAGADO=0
RECUPERADO=0
for i in $(seq 1 24); do
    sleep 5
    req POST /api/turnos/4/productos "$VENTA"
    printf '   intento %s (+%ss) -> %s\n' "$i" "$((i * 5))" "$STATUS"
    if [ "$STATUS" = "201" ]; then RECUPERADO=1; break; fi
done
verificar 'El circuito se cierra y las ventas vuelven a funcionar' "$RECUPERADO"

# El gateway tiene su propia caché de Eureka (~30 s): la ruta directa tarda un poco más en volver.
GATEWAY_OK=0
for i in $(seq 1 18); do
    req GET /api/productos
    if [ "$STATUS" = "200" ]; then GATEWAY_OK=1; break; fi
    sleep 5
done
verificar 'El gateway vuelve a enrutar /api/productos hacia inventario' "$GATEWAY_OK"

printf '\n'
if [ "$FALLOS" -eq 0 ]; then printf '%sCircuit Breaker verificado.%s\n' "$VERDE" "$FIN"; exit 0; fi
printf '%s%s comprobación(es) fallaron.%s\n' "$ROJO" "$FALLOS" "$FIN"; exit 1
