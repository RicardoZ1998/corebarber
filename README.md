# CoreBarber 💈 — Sistema de Gestión de Turnos para Barbería

Aplicación web basada en **microservicios** (Spring Boot + React + PostgreSQL + Docker) para gestionar los turnos, barberos, servicios, clientes e inventario de una **barbería masculina**.

Proyecto final — Desarrollo de Software III.

## Arquitectura

```
                 ┌──────────────────────┐
                 │ Frontend React (nginx)│  :3001
                 └──────────┬───────────┘
                            │ /api/**
                 ┌──────────▼───────────┐      ┌─────────────────────┐
                 │     API Gateway      │─────▶│ Discovery (Eureka)  │ :8761
                 │ JWT + roles   :8090  │      └─────────▲───────────┘
                 └──┬────────┬───────┬──┘                │ registro
        lb://auth   │        │       │  lb://inventario  │
          ┌─────────▼─┐ ┌────▼──────┐ ┌▼───────────────┐ │
          │   auth    │ │  turnos   │ │  inventario    │─┘
          │  :8081    │ │  :8082    │ │    :8083       │
          └─────┬─────┘ └──┬────▲───┘ └──────▲─────────┘
     Feign:     └──────────┘    └────────────┘  Feign + Circuit Breaker
   crear cliente   │                   │        (ventas de productos)
          ┌────────▼───────────────────▼─────────┐
          │ PostgreSQL: auth_db · turnos_db · inventario_db │
          └──────────────────────────────────────┘
```

| Componente | Responsabilidad | Puerto host |
|---|---|---|
| `frontend` | React + Vite servido con nginx (proxy `/api` → gateway) | 3001 |
| `api-gateway` | Spring Cloud Gateway: enrutamiento, validación JWT, autorización por rol | 8090 |
| `discovery-server` | Eureka (Service Discovery) | 8761 |
| `auth-service` | Usuarios, roles, login/registro con JWT | 8081 |
| `turnos-service` | **Servicio principal**: clientes, barberos, horarios, servicios y turnos | 8082 |
| `inventario-service` | Productos de barbería y movimientos de stock | 8083 |
| `postgres` | PostgreSQL 16, una base por microservicio | 5433 |

**Patrones aplicados:** API Gateway, Service Registry (Eureka), Circuit Breaker (Resilience4j), DTO + Service + Repository, Database per Service.

## Modelo de datos (turnos-service)

- `cliente` (**tabla A**)
- `barbero` (**tabla B**)
- `turno` (**tabla C**) → FK a `cliente`, `barbero` y `servicio`
- `horario_barbero` (**tabla D**) → FK a `barbero`
- `servicio` → catálogo de cortes y servicios

Inventario: `producto` y `movimiento_inventario` (FK a `producto`). Auth: `usuario`.

## Ejecución

Requisitos: Docker Desktop.

```bash
docker-compose up --build
```

Luego abrir **http://localhost:3001**.

Los puertos del host se pueden cambiar con variables de entorno, por ejemplo:

```bash
GATEWAY_PORT=8080 FRONTEND_PORT=3000 docker-compose up --build
```

Para reiniciar los datos de prueba: `docker-compose down -v`.

### Usuarios de prueba

| Rol | Usuario | Contraseña |
|---|---|---|
| Administrador | `admin` | `admin123` |
| Barbero | `andres` | `barbero123` |
| Cliente | `santiago` | `cliente123` |

### Documentación de la API (Swagger)

- Auth: http://localhost:8081/swagger-ui.html
- Turnos: http://localhost:8082/swagger-ui.html
- Inventario: http://localhost:8083/swagger-ui.html
- Eureka: http://localhost:8761

### Prueba automática de la API

Con el sistema levantado:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke-test.ps1
```

## Endpoints principales (vía gateway)

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/login` · `/api/auth/register` | Login y registro de clientes (público) |
| CRUD | `/api/usuarios` | Usuarios (ADMIN) |
| CRUD | `/api/clientes` | Clientes |
| CRUD | `/api/barberos` · `/api/barberos/{id}/horarios` | Barberos y horarios |
| CRUD | `/api/servicios` | Catálogo de servicios |
| CRUD | `/api/turnos` | Turnos (filtros `fecha`, `barberoId`, `clienteId`, `estado`) |
| PATCH | `/api/turnos/{id}/estado` | Confirmar, completar, cancelar, no asistió |
| GET | `/api/turnos/disponibilidad` | Horas libres de un barbero para un servicio y fecha |
| GET/POST | `/api/turnos/{id}/productos` | Ventas de productos en el turno (llama a inventario) |
| CRUD | `/api/productos` · `/api/productos/{id}/movimientos` | Inventario |

## Reglas de negocio

- No se reservan turnos en el pasado ni fuera del horario del barbero.
- Un barbero (y un cliente) no puede tener turnos que se crucen; la hora fin se calcula con la duración del servicio.
- Flujo de estados: `PENDIENTE → CONFIRMADO → COMPLETADO / NO_ASISTIO`, y cancelación desde estados activos.
- El cliente solo ve y cancela sus propios turnos, con al menos 2 horas de anticipación.
- Las ventas descuentan stock; no se permite vender sin stock suficiente.

## Desarrollo local sin Docker

```bash
docker-compose up -d postgres discovery-server
cd turnos-service && mvn spring-boot:run      # igual para auth, inventario y api-gateway
cd frontend && npm install && npm run dev     # http://localhost:5173
```
