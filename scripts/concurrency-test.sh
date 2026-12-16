#!/usr/bin/env bash
# Pruebas de concurrencia contra el API Gateway: lanzan peticiones simultáneas y verifican que
# las reglas de negocio se mantienen cuando varias llegan a la vez.
#   1. Varios clientes intentan reservar el MISMO hueco del MISMO barbero: solo uno debe lograrlo.
#   2. El MISMO cliente intenta reservar a la MISMA hora con barberos distintos: solo uno debe lograrlo.
#   3. Varios registros con el mismo nombre de usuario (emails distintos): solo uno debe crearse y
#      no deben quedar clientes huérfanos en turnos-service.
#
# Uso:   ./scripts/concurrency-test.sh [URL_DEL_GATEWAY]        (por defecto http://localhost:8090)
# Requisitos: bash y curl, con el sistema levantado y listo. Deja turnos cancelados como residuo.
# Código de salida: 0 si todo pasa, 1 si alguna comprobación falla, 2 si no puede ejecutarse.

GATEWAY="${1:-${GATEWAY:-http://localhost:8090}}"
FALLOS=0
DIR="$(mktemp -d)"
trap 'rm -rf "$DIR"' EXIT
if [ -t 1 ]; then VERDE=$'\e[32m'; ROJO=$'\e[31m'; FIN=$'\e[0m'; else VERDE=''; ROJO=''; FIN=''; fi

verificar() { # DESCRIPCION 0|1 [DETALLE]
    if [ "$2" = "1" ]; then printf '%s[OK   ]%s %s\n' "$VERDE" "$FIN" "$1"
    else FALLOS=$((FALLOS + 1)); printf '%s[FALLO]%s %s%s\n' "$ROJO" "$FIN" "$1" "${3:+ - $3}"; fi
}
campo() { grep -oE "\"$1\":(\"[^\"]*\"|[^],}]*)" | head -1 | sed -e 's/^"[^"]*"://' -e 's/^"//' -e 's/"$//'; }
fecha_en() { date -d "+$1 day" +%F 2>/dev/null || date -v+"$1"d +%F; }
dia_semana() { date -d "$1" +%u 2>/dev/null || date -j -f %F "$1" +%u; }

api() { # METODO RUTA [CUERPO] -> imprime "CODIGO CUERPO"
    local args=(-s -w '\n%{http_code}' -X "$1" "$GATEWAY$2" -H "Authorization: Bearer $TOKEN")
    [ -n "${3:-}" ] && args+=(-H 'Content-Type: application/json' --data "$3")
    curl "${args[@]}" 2>/dev/null
}
# paralelo N COMANDO... -> ejecuta N veces en segundo plano; el código HTTP de la i-ésima queda en $DIR/r_i
disparar() { # indice METODO RUTA CUERPO
    local i="$1"; shift
    ( api "$@" | tail -1 > "$DIR/r_$i" ) &
}
contar() { for f in "$DIR"/r_*; do cat "$f"; echo; done 2>/dev/null | grep -c "^$1\$"; }
limpiar_resultados() { rm -f "$DIR"/r_*; }

TOKEN="$(curl -s -X POST "$GATEWAY/api/auth/login" -H 'Content-Type: application/json' \
    -d '{"username":"admin","password":"admin123"}' | campo token)"
[ -z "$TOKEN" ] && { echo "No se pudo iniciar sesión en $GATEWAY. ¿Está levantado el sistema?"; exit 2; }

horas_libres() { # BARBERO SERVICIO FECHA -> horas libres (HH:MM), una por línea y ordenadas
    api GET "/api/turnos/disponibilidad?barberoId=$1&fecha=$3&servicioId=$2" | head -1 \
        | grep -oE '"horas":\[[^]]*\]' | grep -oE '[0-9]{2}:[0-9]{2}' | sort
}

# Primer día laborable (martes a viernes) con huecos libres en los 3 barberos sembrados.
# Se consultan los huecos reales para no chocar con turnos que dejaron ejecuciones anteriores.
FECHA=''; COMUNES=''
for n in $(seq 1 21); do
    f="$(fecha_en "$n")"; d="$(dia_semana "$f")"
    { [ "$d" -ge 2 ] && [ "$d" -le 5 ]; } || continue
    comunes="$(comm -12 <(comm -12 <(horas_libres 1 1 "$f") <(horas_libres 2 1 "$f")) <(horas_libres 3 1 "$f"))"
    if [ -n "$comunes" ]; then FECHA="$f"; COMUNES="$comunes"; break; fi
done
[ -z "$FECHA" ] && { echo "No hay un día con huecos libres para probar. Reinicie los datos: docker compose down -v"; exit 2; }
SUF="$RANDOM$$"

# ---------------------------------------------------------------- 1. mismo barbero, distintos clientes
printf '== 1. Cinco clientes reservan el mismo hueco del mismo barbero\n'
CLIENTES=()
for i in 1 2 3 4 5; do
    id="$(api POST /api/clientes "{\"nombres\":\"Conc$i\",\"apellidos\":\"Prueba\",\"telefono\":\"3000000$i$i\",\"email\":\"conc$i.$SUF@mail.com\"}" | head -1 | campo id)"
    CLIENTES+=("$id")
done
limpiar_resultados
HORA="$(horas_libres 1 2 "$FECHA" | tail -1)"   # hueco libre del barbero 1 para el servicio de 45 min
for i in 0 1 2 3 4; do
    disparar "a$i" POST /api/turnos "{\"clienteId\":${CLIENTES[$i]},\"barberoId\":1,\"servicioId\":2,\"fecha\":\"$FECHA\",\"horaInicio\":\"$HORA\"}"
done
wait
CREADOS="$(contar 201)"; CONFLICTOS="$(contar 409)"
printf '   %s en %s a las %s -> %s creado(s), %s conflicto(s)\n' "barbero 1" "$FECHA" "$HORA" "$CREADOS" "$CONFLICTOS"
verificar 'Exactamente un turno se crea para el hueco' "$([ "$CREADOS" = "1" ] && echo 1 || echo 0)" "$CREADOS creados"
verificar 'Los demás reciben 409 (conflicto)' "$([ "$CONFLICTOS" = "4" ] && echo 1 || echo 0)" "$CONFLICTOS conflictos"

# ---------------------------------------------------------------- 2. mismo cliente, distintos barberos
printf '\n== 2. Un mismo cliente reserva a la vez con tres barberos distintos\n'
limpiar_resultados
CLIENTE_B="$(api POST /api/clientes "{\"nombres\":\"ConcB\",\"apellidos\":\"Prueba\",\"telefono\":\"3000000099\",\"email\":\"concb.$SUF@mail.com\"}" | head -1 | campo id)"
HORA2="$(comm -12 <(comm -12 <(horas_libres 1 1 "$FECHA") <(horas_libres 2 1 "$FECHA")) <(horas_libres 3 1 "$FECHA") | tail -1)"
[ -z "$HORA2" ] && HORA2="$(printf '%s\n' "$COMUNES" | tail -1)"
for b in 1 2 3; do
    disparar "b$b" POST /api/turnos "{\"clienteId\":$CLIENTE_B,\"barberoId\":$b,\"servicioId\":1,\"fecha\":\"$FECHA\",\"horaInicio\":\"$HORA2\"}"
done
wait
CREADOS="$(contar 201)"
printf '   cliente %s a las %s -> %s creado(s)\n' "$CLIENTE_B" "$HORA2" "$CREADOS"
verificar 'El cliente solo obtiene un turno a esa hora' "$([ "$CREADOS" = "1" ] && echo 1 || echo 0)" "$CREADOS creados"

# ---------------------------------------------------------------- 3. registros simultáneos
printf '\n== 3. Cuatro registros simultáneos con el mismo usuario y emails distintos\n'
total_clientes() { api GET /api/clientes | head -1 | grep -o '"email"' | wc -l; }
ANTES="$(total_clientes)"
limpiar_resultados
for i in 1 2 3 4; do
    disparar "c$i" POST /api/auth/register "{\"username\":\"reg$SUF\",\"password\":\"secreto1\",\"email\":\"reg$i.$SUF@mail.com\",\"nombres\":\"Reg\",\"apellidos\":\"Concurrente\",\"telefono\":\"3150001122\"}"
done
wait
CREADOS="$(contar 201)"
DESPUES="$(total_clientes)"
printf '   %s registro(s) creado(s); clientes en turnos: %s -> %s\n' "$CREADOS" "$ANTES" "$DESPUES"
verificar 'Solo un registro se completa' "$([ "$CREADOS" = "1" ] && echo 1 || echo 0)" "$CREADOS creados"
verificar 'No quedan clientes huérfanos en turnos-service' \
    "$([ "$((DESPUES - ANTES))" = "$CREADOS" ] && echo 1 || echo 0)" "$((DESPUES - ANTES)) clientes nuevos para $CREADOS registro(s)"

printf '\n'
if [ "$FALLOS" -eq 0 ]; then printf '%sConcurrencia verificada.%s\n' "$VERDE" "$FIN"; exit 0; fi
printf '%s%s comprobación(es) fallaron.%s\n' "$ROJO" "$FALLOS" "$FIN"; exit 1
