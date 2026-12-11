# Prueba de humo de la API de CoreBarber a través del API Gateway.
# Uso: powershell -File scripts/smoke-test.ps1 [-Gateway http://localhost:8090]
param([string]$Gateway = 'http://localhost:8090')

$ErrorActionPreference = 'Stop'
$script:fallos = 0

function Invocar {
    param([string]$Metodo, [string]$Ruta, $Cuerpo = $null, [string]$Token = $null)
    $headers = @{}
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $params = @{ Method = $Metodo; Uri = "$Gateway$Ruta"; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $Cuerpo) {
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = [Text.Encoding]::UTF8.GetBytes(($Cuerpo | ConvertTo-Json -Compress))
    }
    try {
        $r = Invoke-WebRequest @params
        $data = if ($r.Content) { $r.Content | ConvertFrom-Json } else { $null }
        return [pscustomobject]@{ Status = [int]$r.StatusCode; Data = $data; Mensaje = $null }
    } catch {
        $status = [int]$_.Exception.Response.StatusCode
        $msg = $null
        if ($_.ErrorDetails.Message) { $msg = ($_.ErrorDetails.Message | ConvertFrom-Json).message }
        return [pscustomobject]@{ Status = $status; Data = $null; Mensaje = $msg }
    }
}

function Esperar {
    param([string]$Descripcion, $Respuesta, [int]$Esperado)
    $ok = $Respuesta.Status -eq $Esperado
    if (-not $ok) { $script:fallos++ }
    $marca = if ($ok) { 'OK  ' } else { 'FALLO' }
    $detalle = if ($Respuesta.Mensaje) { " - $($Respuesta.Mensaje)" } else { '' }
    Write-Host ("[{0}] {1} -> {2} (esperado {3}){4}" -f $marca, $Descripcion, $Respuesta.Status, $Esperado, $detalle)
    return $Respuesta.Data
}

Write-Host "== Autenticacion"
$admin = Esperar 'Login admin' (Invocar POST /api/auth/login @{ username = 'admin'; password = 'admin123' }) 200
$cliente = Esperar 'Login cliente' (Invocar POST /api/auth/login @{ username = 'santiago'; password = 'cliente123' }) 200
$barbero = Esperar 'Login barbero' (Invocar POST /api/auth/login @{ username = 'andres'; password = 'barbero123' }) 200
Esperar 'Login con contrasena erronea' (Invocar POST /api/auth/login @{ username = 'admin'; password = 'mala' }) 401 | Out-Null
$TA = $admin.token; $TC = $cliente.token; $TB = $barbero.token

Write-Host "== Seguridad en el gateway"
Esperar 'Catalogo de servicios publico' (Invocar GET /api/servicios) 200 | Out-Null
Esperar 'Turnos sin token' (Invocar GET /api/turnos) 401 | Out-Null
Esperar 'Token invalido' (Invocar GET /api/turnos $null 'abc.def.ghi') 401 | Out-Null
Esperar 'Cliente lista todos los clientes' (Invocar GET /api/clientes $null $TC) 403 | Out-Null
Esperar 'Cliente ve su propio perfil' (Invocar GET "/api/clientes/$($cliente.usuario.referenciaId)" $null $TC) 200 | Out-Null
Esperar 'Cliente ve perfil ajeno' (Invocar GET /api/clientes/2 $null $TC) 403 | Out-Null
Esperar 'Cliente lista usuarios' (Invocar GET /api/usuarios $null $TC) 403 | Out-Null
Esperar 'Barbero crea servicio' (Invocar POST /api/servicios @{ nombre = 'X'; precio = 1000; duracionMinutos = 30 } $TB) 403 | Out-Null
Esperar 'Barbero consulta inventario' (Invocar GET /api/productos $null $TB) 200 | Out-Null

$turnosCliente = Esperar 'Cliente lista sus turnos' (Invocar GET /api/turnos $null $TC) 200
$ajenos = @($turnosCliente | Where-Object { $_.clienteId -ne $cliente.usuario.referenciaId })
if ($ajenos.Count -gt 0) { $script:fallos++; Write-Host "[FALLO] El cliente ve turnos de otros clientes" }

Write-Host "== Reglas de negocio de turnos"
$dia = (Get-Date).AddDays(1)
while ($dia.DayOfWeek -eq 'Sunday') { $dia = $dia.AddDays(1) }
$fecha = $dia.ToString('yyyy-MM-dd')
$disp = Esperar "Disponibilidad barbero 1 el $fecha" (Invocar GET "/api/turnos/disponibilidad?barberoId=1&fecha=$fecha&servicioId=2" $null $TC) 200
Write-Host "      Horas libres: $($disp.horas -join ', ')"
$hora = $disp.horas[-1]

$turno = Esperar "Cliente reserva a las $hora" (Invocar POST /api/turnos @{ barberoId = 1; servicioId = 2; fecha = $fecha; horaInicio = $hora; observaciones = 'Prueba automatica' } $TC) 201
Write-Host "      Turno #$($turno.id): $($turno.horaInicio)-$($turno.horaFin), cliente $($turno.clienteNombre)"
$disp2 = Invocar GET "/api/turnos/disponibilidad?barberoId=1&fecha=$fecha&servicioId=2" $null $TC
if ($disp2.Data.horas -contains $hora) { $script:fallos++; Write-Host "[FALLO] La hora reservada sigue disponible" }

Esperar 'Turno que se cruza con otro' (Invocar POST /api/turnos @{ clienteId = 2; barberoId = 1; servicioId = 1; fecha = $fecha; horaInicio = $hora } $TA) 409 | Out-Null
Esperar 'Turno fuera del horario' (Invocar POST /api/turnos @{ clienteId = 2; barberoId = 1; servicioId = 1; fecha = $fecha; horaInicio = '06:00' } $TA) 400 | Out-Null
Esperar 'Turno en fecha pasada' (Invocar POST /api/turnos @{ clienteId = 2; barberoId = 1; servicioId = 1; fecha = '2020-01-01'; horaInicio = '10:00' } $TA) 400 | Out-Null
Esperar 'Cliente intenta confirmar' (Invocar PATCH "/api/turnos/$($turno.id)/estado" @{ estado = 'CONFIRMADO' } $TC) 403 | Out-Null
Esperar 'Barbero confirma' (Invocar PATCH "/api/turnos/$($turno.id)/estado" @{ estado = 'CONFIRMADO' } $TB) 200 | Out-Null
Esperar 'Completar turno futuro' (Invocar PATCH "/api/turnos/$($turno.id)/estado" @{ estado = 'COMPLETADO' } $TB) 400 | Out-Null

Write-Host "== Comunicacion turnos -> inventario (Feign + Circuit Breaker)"
$stockAntes = (Invocar GET /api/productos/4 $null $TA).Data.stock
$venta = Esperar 'Venta de 2 aceites en el turno' (Invocar POST "/api/turnos/$($turno.id)/productos" @{ productoId = 4; cantidad = 2 } $TB) 201
$stockDespues = (Invocar GET /api/productos/4 $null $TA).Data.stock
Write-Host "      Total venta: $($venta.total) | stock $stockAntes -> $stockDespues"
if ($stockDespues -ne $stockAntes - 2) { $script:fallos++; Write-Host "[FALLO] El stock no se descontó" }
Esperar 'Venta sin stock suficiente' (Invocar POST "/api/turnos/$($turno.id)/productos" @{ productoId = 8; cantidad = 999 } $TB) 400 | Out-Null
$vendidos = Esperar 'Cliente ve productos de su turno' (Invocar GET "/api/turnos/$($turno.id)/productos" $null $TC) 200
Write-Host "      Productos en el turno: $(@($vendidos).Count)"

Write-Host "== Integridad y validaciones"
Esperar 'Eliminar cliente con turnos' (Invocar DELETE /api/clientes/1 $null $TA) 409 | Out-Null
Esperar 'Servicio con datos invalidos' (Invocar POST /api/servicios @{ nombre = ''; precio = -1; duracionMinutos = 5 } $TA) 400 | Out-Null
Esperar 'Cliente cancela su turno' (Invocar PATCH "/api/turnos/$($turno.id)/estado" @{ estado = 'CANCELADO' } $TC) 200 | Out-Null

Write-Host "== Registro de cliente (auth-service -> turnos-service)"
$sufijo = Get-Random -Maximum 99999
$registro = Esperar 'Registro de cliente nuevo' (Invocar POST /api/auth/register @{ username = "cliente$sufijo"; password = 'secreto1'; email = "cliente$sufijo@mail.com"; nombres = 'Pedro'; apellidos = 'Perez'; telefono = '3150001122' }) 201
Write-Host "      Usuario $($registro.usuario.username) rol $($registro.usuario.rol) -> cliente #$($registro.usuario.referenciaId)"
Esperar 'Registro con email duplicado' (Invocar POST /api/auth/register @{ username = "otro$sufijo"; password = 'secreto1'; email = "cliente$sufijo@mail.com"; nombres = 'Pedro'; apellidos = 'Perez'; telefono = '3150001122' }) 409 | Out-Null

Write-Host ""
if ($script:fallos -eq 0) { Write-Host "Todas las pruebas pasaron." } else { Write-Host "$($script:fallos) prueba(s) fallaron."; exit 1 }
