#!/usr/bin/env bash
# Prueba de humo de la API de CoreBarber a través del API Gateway.
# Equivalente en bash de smoke-test.ps1 (Linux, macOS y Git Bash en Windows),
# más ciclos CRUD completos de servicios, clientes, barberos (con horarios) y productos.
#
# Uso:   ./scripts/smoke-test.sh [URL_DEL_GATEWAY]        (por defecto http://localhost:8090)
#        GATEWAY=http://localhost:8080 ./scripts/smoke-test.sh
# Requisitos: bash y curl. Código de salida: 0 si todo pasa, 1 si alguna prueba falla,
#             2 si el sistema no responde (espera hasta ~3 minutos a que esté listo).
#
# Cada ejecución deja datos de prueba (un turno cancelado, un cliente nuevo, una venta de
# producto). Para restablecer los datos iniciales: docker compose down -v && docker compose up --build

GATEWAY="${1:-${GATEWAY:-http://localhost:8090}}"
FALLOS=0
TOTAL=0
TMP="$(mktemp)"
trap 'rm -f "$TMP"' EXIT

if [ -t 1 ]; then VERDE=$'\e[32m'; ROJO=$'\e[31m'; FIN=$'\e[0m'; else VERDE=''; ROJO=''; FIN=''; fi

STATUS=''
RESP=''

# req METODO RUTA [TOKEN] [CUERPO_JSON]  ->  deja STATUS y RESP
req() {
    local args=(-s -o "$TMP" -w '%{http_code}' -X "$1" "$GATEWAY$2" -H 'Accept: application/json')
    [ -n "${3:-}" ] && args+=(-H "Authorization: Bearer $3")
    [ -n "${4:-}" ] && args+=(-H 'Content-Type: application/json; charset=utf-8' --data "$4")
    STATUS="$(curl "${args[@]}" 2>/dev/null)"
    [ -z "$STATUS" ] && STATUS=000
    RESP="$(cat "$TMP" 2>/dev/null)"
}

# campo CLAVE -> primer valor de "CLAVE" en la última respuesta JSON (sin comillas)
campo() {
    printf '%s' "$RESP" \
        | grep -oE "\"$1\":(\"[^\"]*\"|[^],}]*)" | head -1 \
        | sed -e 's/^"[^"]*"://' -e 's/^"//' -e 's/"$//'
}

# ok DESCRIPCION CONDICION_BOOLEANA(0|1) [DETALLE]
verificar() {
    TOTAL=$((TOTAL + 1))
    if [ "$2" = "1" ]; then
        printf '%s[OK   ]%s %s\n' "$VERDE" "$FIN" "$1"
    else
        FALLOS=$((FALLOS + 1))
        printf '%s[FALLO]%s %s%s\n' "$ROJO" "$FIN" "$1" "${3:+ - $3}"
    fi
}

# esperar DESCRIPCION CODIGO_ESPERADO  (usa STATUS/RESP de la última petición)
esperar() {
    local ok=0 msg
    [ "$STATUS" = "$2" ] && ok=1
    msg="$(campo message)"
    verificar "$1 -> $STATUS (esperado $2)" "$ok" "$msg"
}

# Atajo: ejecuta la petición y verifica el código.  llamar DESC ESPERADO METODO RUTA [TOKEN] [CUERPO]
llamar() {
    local desc="$1" esperado="$2"
    shift 2
    req "$@"
    esperar "$desc" "$esperado"
}

seccion() { printf '\n== %s\n' "$1"; }

# fecha_en N  -> fecha (yyyy-mm-dd) dentro de N días; compatible con GNU y BSD date
fecha_en() { date -d "+$1 day" +%F 2>/dev/null || date -v+"$1"d +%F; }
dia_semana() { date -d "$1" +%u 2>/dev/null || date -j -f %F "$1" +%u; }

# ---------------------------------------------------------------- espera inicial
# Tras `docker compose up` los servicios tardan hasta ~30 s en verse entre sí (caché de Eureka),
# por eso se espera a que respondan el gateway, auth, inventario y la comunicación turnos -> inventario.
printf 'Gateway: %s\n' "$GATEWAY"
listo=0
for _ in $(seq 1 60); do
    req GET /api/servicios
    if [ "$STATUS" = "200" ]; then
        req POST /api/auth/login '' '{"username":"admin","password":"admin123"}'
        if [ "$STATUS" = "200" ]; then
            T_ESPERA="$(campo token)"
            req GET /api/productos "$T_ESPERA"                # gateway -> inventario
            if [ "$STATUS" = "200" ]; then
                req GET /api/turnos/1/productos "$T_ESPERA"   # turnos -> inventario (Feign)
                [ "$STATUS" = "200" ] && { listo=1; break; }
            fi
        fi
    fi
    sleep 3
done
if [ "$listo" != "1" ]; then
    printf '%sEl sistema no está listo en %s (último código: %s). ¿Está levantado?%s\n' \
        "$ROJO" "$GATEWAY" "$STATUS" "$FIN"
    exit 2
fi

# ---------------------------------------------------------------- autenticación
seccion 'Autenticación'
login() { req POST /api/auth/login '' "{\"username\":\"$1\",\"password\":\"$2\"}"; }

login admin admin123;       esperar 'Login admin' 200;    TA="$(campo token)"
login santiago cliente123;  esperar 'Login cliente' 200;  TC="$(campo token)"; REF_CLIENTE="$(campo referenciaId)"
login andres barbero123;    esperar 'Login barbero' 200;  TB="$(campo token)"
login admin mala;           esperar 'Login con contraseña errónea' 401
verificar 'Los tokens se obtuvieron' "$([ -n "$TA" ] && [ -n "$TC" ] && [ -n "$TB" ] && echo 1 || echo 0)"
if [ -z "$TA" ] || [ -z "$TC" ] || [ -z "$TB" ]; then
    printf '%sSin tokens no se puede continuar. Revise los usuarios de prueba.%s\n' "$ROJO" "$FIN"
    exit 1
fi

# ---------------------------------------------------------------- seguridad en el gateway
seccion 'Seguridad en el gateway'
llamar 'Catálogo de servicios público' 200 GET /api/servicios
llamar 'Turnos sin token' 401 GET /api/turnos
llamar 'Token inválido' 401 GET /api/turnos abc.def.ghi
llamar 'Cliente lista todos los clientes' 403 GET /api/clientes "$TC"
llamar 'Cliente ve su propio perfil' 200 GET "/api/clientes/$REF_CLIENTE" "$TC"
llamar 'Cliente ve perfil ajeno' 403 GET /api/clientes/2 "$TC"
llamar 'Cliente lista usuarios' 403 GET /api/usuarios "$TC"
llamar 'Barbero crea servicio' 403 POST /api/servicios "$TB" '{"nombre":"X","precio":1000,"duracionMinutos":30}'
llamar 'Barbero consulta inventario' 200 GET /api/productos "$TB"
llamar 'Cliente consulta inventario' 403 GET /api/productos "$TC"
llamar 'Cliente lista sus turnos' 200 GET /api/turnos "$TC"
AJENOS="$(printf '%s' "$RESP" | grep -oE '"clienteId":[0-9]+' | sort -u | grep -vc "\"clienteId\":$REF_CLIENTE\$")"
verificar 'El cliente solo ve turnos propios' "$([ "$AJENOS" = "0" ] && echo 1 || echo 0)" "ve turnos de otros clientes"

# ---------------------------------------------------------------- reglas de turnos
seccion 'Reglas de negocio de turnos'
FECHA="$(fecha_en 1)"
[ "$(dia_semana "$FECHA")" = "7" ] && FECHA="$(fecha_en 2)"
RUTA_DISP="/api/turnos/disponibilidad?barberoId=1&fecha=$FECHA&servicioId=2"
llamar "Disponibilidad barbero 1 el $FECHA" 200 GET "$RUTA_DISP" "$TC"
HORAS="$(printf '%s' "$RESP" | grep -oE '"horas":\[[^]]*\]' | grep -oE '[0-9]{2}:[0-9]{2}')"
printf '      Horas libres: %s\n' "$(printf '%s' "$HORAS" | tr '\n' ' ')"
verificar 'Hay al menos una hora libre' "$([ -n "$HORAS" ] && echo 1 || echo 0)"
[ -z "$HORAS" ] && { printf '%sNo hay horas libres para probar reservas.%s\n' "$ROJO" "$FIN"; exit 1; }

# Se prueba desde la última hora hacia atrás: una hora libre para el barbero puede estar ocupada
# para el cliente (409), p. ej. por turnos que dejaron ejecuciones anteriores.
HORA=''
for h in $(printf '%s\n' "$HORAS" | sort -r); do
    req POST /api/turnos "$TC" \
        "{\"barberoId\":1,\"servicioId\":2,\"fecha\":\"$FECHA\",\"horaInicio\":\"$h\",\"observaciones\":\"Prueba automática\"}"
    HORA="$h"
    [ "$STATUS" != "409" ] && break
done
esperar "Cliente reserva a las $HORA" 201
TURNO="$(campo id)"
if [ "$STATUS" != "201" ] || [ -z "$TURNO" ]; then
    printf '%sNo se pudo reservar un turno; se omiten las pruebas que dependen de él.%s\n' "$ROJO" "$FIN"
    printf '\n%s%s de %s prueba(s) fallaron.%s\n' "$ROJO" "$FALLOS" "$TOTAL" "$FIN"
    exit 1
fi
printf '      Turno #%s: %s-%s\n' "$TURNO" "$(campo horaInicio)" "$(campo horaFin)"

req GET "$RUTA_DISP" "$TC"
verificar 'La hora reservada ya no está disponible' \
    "$(printf '%s' "$RESP" | grep -q "\"$HORA" && echo 0 || echo 1)"

llamar 'Turno que se cruza con otro' 409 POST /api/turnos "$TA" \
    "{\"clienteId\":2,\"barberoId\":1,\"servicioId\":1,\"fecha\":\"$FECHA\",\"horaInicio\":\"$HORA\"}"
llamar 'Turno fuera del horario' 400 POST /api/turnos "$TA" \
    "{\"clienteId\":2,\"barberoId\":1,\"servicioId\":1,\"fecha\":\"$FECHA\",\"horaInicio\":\"06:00\"}"
llamar 'Turno en fecha pasada' 400 POST /api/turnos "$TA" \
    '{"clienteId":2,"barberoId":1,"servicioId":1,"fecha":"2020-01-01","horaInicio":"10:00"}'
llamar 'Cliente intenta confirmar' 403 PATCH "/api/turnos/$TURNO/estado" "$TC" '{"estado":"CONFIRMADO"}'
llamar 'Barbero confirma' 200 PATCH "/api/turnos/$TURNO/estado" "$TB" '{"estado":"CONFIRMADO"}'
llamar 'Completar un turno futuro' 400 PATCH "/api/turnos/$TURNO/estado" "$TB" '{"estado":"COMPLETADO"}'

# ---------------------------------------------------------------- permisos del barbero
seccion 'Permisos de escritura del barbero (solo sus propios turnos)'
# andres es el barbero 1; el turno sembrado #5 pertenece al barbero 2.
CUERPO_EDICION="{\"barberoId\":1,\"servicioId\":2,\"fecha\":\"$FECHA\",\"horaInicio\":\"$HORA\",\"observaciones\":\"Editado por su barbero\"}"
llamar 'Barbero consulta un turno de otro barbero (lectura abierta)' 200 GET /api/turnos/5 "$TB"
llamar 'Barbero cambia el estado de un turno ajeno' 403 PATCH /api/turnos/5/estado "$TB" '{"estado":"CONFIRMADO"}'
llamar 'Barbero edita un turno ajeno' 403 PUT /api/turnos/5 "$TB" "$CUERPO_EDICION"
llamar 'Barbero registra una venta en un turno ajeno' 403 POST /api/turnos/5/productos "$TB" '{"productoId":4,"cantidad":1}'
llamar 'Barbero reasigna su turno a otro barbero' 403 PUT "/api/turnos/$TURNO" "$TB" \
    "{\"barberoId\":2,\"servicioId\":2,\"fecha\":\"$FECHA\",\"horaInicio\":\"$HORA\"}"
llamar 'Barbero edita su propio turno' 200 PUT "/api/turnos/$TURNO" "$TB" "$CUERPO_EDICION"
llamar 'Administrador edita cualquier turno' 200 PUT "/api/turnos/$TURNO" "$TA" "$CUERPO_EDICION"

# ---------------------------------------------------------------- turnos -> inventario
seccion 'Comunicación turnos -> inventario (Feign + Circuit Breaker)'
req GET /api/productos/4 "$TA"; STOCK_ANTES="$(campo stock)"
req POST "/api/turnos/$TURNO/productos" "$TB" '{"productoId":4,"cantidad":1}'
esperar 'Venta de 1 aceite en el turno' 201
printf '      Total venta: %s\n' "$(campo total)"
req GET /api/productos/4 "$TA"; STOCK_DESPUES="$(campo stock)"
printf '      Stock %s -> %s\n' "$STOCK_ANTES" "$STOCK_DESPUES"
verificar 'El stock se descontó' \
    "$([ -n "$STOCK_ANTES" ] && [ "$STOCK_DESPUES" = "$((STOCK_ANTES - 1))" ] && echo 1 || echo 0)"
llamar 'Venta sin stock suficiente' 400 POST "/api/turnos/$TURNO/productos" "$TB" '{"productoId":8,"cantidad":999}'
llamar 'Cliente no puede registrar ventas' 403 POST "/api/turnos/$TURNO/productos" "$TC" '{"productoId":4,"cantidad":1}'
llamar 'Cliente ve productos de su turno' 200 GET "/api/turnos/$TURNO/productos" "$TC"
verificar 'La venta aparece en el turno' "$(printf '%s' "$RESP" | grep -q '"productoId":4' && echo 1 || echo 0)"

# ---------------------------------------------------------------- integridad
seccion 'Integridad y validaciones'
llamar 'Eliminar cliente con turnos' 409 DELETE /api/clientes/1 "$TA"
llamar 'Servicio con datos inválidos' 400 POST /api/servicios "$TA" '{"nombre":"","precio":-1,"duracionMinutos":5}'
llamar 'Recurso inexistente' 404 GET /api/servicios/999999
llamar 'Cliente cancela su turno' 200 PATCH "/api/turnos/$TURNO/estado" "$TC" '{"estado":"CANCELADO"}'

# ---------------------------------------------------------------- CRUD
SUF="$RANDOM$$"
seccion 'CRUD de servicios'
llamar 'Crear servicio' 201 POST /api/servicios "$TA" \
    "{\"nombre\":\"Prueba CRUD $SUF\",\"descripcion\":\"temporal\",\"precio\":12000,\"duracionMinutos\":30}"
ID="$(campo id)"
llamar 'Leer servicio' 200 GET "/api/servicios/$ID"
llamar 'Actualizar servicio' 200 PUT "/api/servicios/$ID" "$TA" \
    "{\"nombre\":\"Prueba CRUD $SUF\",\"descripcion\":\"editado\",\"precio\":15000,\"duracionMinutos\":45,\"activo\":true}"
verificar 'El servicio quedó actualizado' "$([ "$(campo duracionMinutos)" = "45" ] && echo 1 || echo 0)"
llamar 'Eliminar servicio' 204 DELETE "/api/servicios/$ID" "$TA"
llamar 'Servicio eliminado ya no existe' 404 GET "/api/servicios/$ID"

seccion 'CRUD de clientes'
llamar 'Crear cliente' 201 POST /api/clientes "$TA" \
    "{\"nombres\":\"Prueba\",\"apellidos\":\"Crud\",\"telefono\":\"3000000000\",\"email\":\"crud$SUF@mail.com\"}"
ID="$(campo id)"
llamar 'Leer cliente' 200 GET "/api/clientes/$ID" "$TA"
llamar 'Actualizar cliente' 200 PUT "/api/clientes/$ID" "$TA" \
    "{\"nombres\":\"Prueba\",\"apellidos\":\"Editado\",\"telefono\":\"3000000001\",\"email\":\"crud$SUF@mail.com\"}"
llamar 'Email de cliente duplicado' 409 POST /api/clientes "$TA" \
    "{\"nombres\":\"Otra\",\"apellidos\":\"Persona\",\"telefono\":\"3000000002\",\"email\":\"crud$SUF@mail.com\"}"
llamar 'Eliminar cliente' 204 DELETE "/api/clientes/$ID" "$TA"

seccion 'CRUD de barberos y horarios'
llamar 'Crear barbero' 201 POST /api/barberos "$TA" \
    "{\"nombres\":\"Prueba\",\"apellidos\":\"Barbero\",\"telefono\":\"3000000003\",\"email\":\"barbero$SUF@corebarber.com\",\"especialidad\":\"Pruebas\",\"aniosExperiencia\":1,\"activo\":true}"
ID="$(campo id)"
llamar 'Leer barbero' 200 GET "/api/barberos/$ID"
llamar 'Crear horario' 201 POST "/api/barberos/$ID/horarios" "$TA" \
    '{"diaSemana":"MONDAY","horaInicio":"09:00","horaFin":"17:00"}'
HID="$(campo id)"
llamar 'Horario duplicado para el mismo día' 409 POST "/api/barberos/$ID/horarios" "$TA" \
    '{"diaSemana":"MONDAY","horaInicio":"10:00","horaFin":"12:00"}'
llamar 'Horario con rango inválido' 400 POST "/api/barberos/$ID/horarios" "$TA" \
    '{"diaSemana":"TUESDAY","horaInicio":"18:00","horaFin":"09:00"}'
llamar 'Actualizar horario' 200 PUT "/api/barberos/$ID/horarios/$HID" "$TA" \
    '{"diaSemana":"MONDAY","horaInicio":"08:00","horaFin":"16:00"}'
llamar 'Eliminar horario' 204 DELETE "/api/barberos/$ID/horarios/$HID" "$TA"
llamar 'Actualizar barbero' 200 PUT "/api/barberos/$ID" "$TA" \
    "{\"nombres\":\"Prueba\",\"apellidos\":\"Editado\",\"telefono\":\"3000000003\",\"email\":\"barbero$SUF@corebarber.com\",\"especialidad\":\"Pruebas\",\"aniosExperiencia\":2,\"activo\":false}"
llamar 'Eliminar barbero' 204 DELETE "/api/barberos/$ID" "$TA"

seccion 'CRUD de productos (inventario)'
llamar 'Crear producto con stock inicial' 201 POST /api/productos "$TA" \
    "{\"nombre\":\"Producto prueba $SUF\",\"marca\":\"Test\",\"categoria\":\"OTROS\",\"descripcion\":\"temporal\",\"precio\":9000,\"stock\":5,\"stockMinimo\":2}"
ID="$(campo id)"
llamar 'Leer producto' 200 GET "/api/productos/$ID" "$TA"
verificar 'El stock inicial es 5' "$([ "$(campo stock)" = "5" ] && echo 1 || echo 0)"
llamar 'Registrar entrada de stock' 201 POST "/api/productos/$ID/movimientos" "$TA" \
    '{"tipo":"ENTRADA","cantidad":3,"motivo":"Prueba"}'
llamar 'Registrar salida mayor al stock' 400 POST "/api/productos/$ID/movimientos" "$TA" \
    '{"tipo":"SALIDA","cantidad":100,"motivo":"Prueba"}'
llamar 'Listar movimientos del producto' 200 GET "/api/productos/$ID/movimientos" "$TA"
llamar 'Actualizar producto' 200 PUT "/api/productos/$ID" "$TA" \
    "{\"nombre\":\"Producto prueba $SUF\",\"marca\":\"Test\",\"categoria\":\"OTROS\",\"descripcion\":\"editado\",\"precio\":9500,\"stockMinimo\":2}"
llamar 'Eliminar producto' 204 DELETE "/api/productos/$ID" "$TA"

seccion 'CRUD de usuarios'
llamar 'Crear usuario' 201 POST /api/usuarios "$TA" \
    "{\"username\":\"usr$SUF\",\"email\":\"usr$SUF@mail.com\",\"password\":\"secreto1\",\"rol\":\"CLIENTE\",\"referenciaId\":1}"
ID="$(campo id)"
llamar 'Leer usuario' 200 GET "/api/usuarios/$ID" "$TA"
llamar 'Usuario duplicado' 409 POST /api/usuarios "$TA" \
    "{\"username\":\"usr$SUF\",\"email\":\"otro$SUF@mail.com\",\"password\":\"secreto1\",\"rol\":\"CLIENTE\",\"referenciaId\":1}"
llamar 'Eliminar usuario' 204 DELETE "/api/usuarios/$ID" "$TA"

# ---------------------------------------------------------------- registro
seccion 'Registro de cliente (auth-service -> turnos-service)'
CUERPO_REG="{\"username\":\"cliente$SUF\",\"password\":\"secreto1\",\"email\":\"cliente$SUF@mail.com\",\"nombres\":\"Pedro\",\"apellidos\":\"Pérez\",\"telefono\":\"3150001122\"}"
for _ in 1 2 3 4 5 6; do   # auth -> turnos puede tardar en resolverse justo tras el arranque
    req POST /api/auth/register '' "$CUERPO_REG"
    [ "$STATUS" != "503" ] && break
    sleep 5
done
esperar 'Registro de cliente nuevo' 201
printf '      Usuario %s rol %s -> cliente #%s\n' "$(campo username)" "$(campo rol)" "$(campo referenciaId)"
llamar 'Registro con email duplicado' 409 POST /api/auth/register '' \
    "{\"username\":\"otro$SUF\",\"password\":\"secreto1\",\"email\":\"cliente$SUF@mail.com\",\"nombres\":\"Pedro\",\"apellidos\":\"Pérez\",\"telefono\":\"3150001122\"}"
llamar 'Registro con datos inválidos' 400 POST /api/auth/register '' \
    '{"username":"a","password":"1","email":"no-es-email","nombres":"","apellidos":"","telefono":"x"}'

# ---------------------------------------------------------------- resumen
printf '\n'
if [ "$FALLOS" -eq 0 ]; then
    printf '%sTodas las pruebas pasaron (%s).%s\n' "$VERDE" "$TOTAL" "$FIN"
    exit 0
fi
printf '%s%s de %s prueba(s) fallaron.%s\n' "$ROJO" "$FALLOS" "$TOTAL" "$FIN"
exit 1
