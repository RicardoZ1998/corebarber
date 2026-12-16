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
| `discovery-server` | Eureka (Service Discovery) | 8761 (solo `127.0.0.1`) |
| `auth-service` | Usuarios, roles, login/registro con JWT | no publicado (interno 8081) |
| `turnos-service` | **Servicio principal**: clientes, barberos, horarios, servicios y turnos | no publicado (interno 8082) |
| `inventario-service` | Productos de barbería y movimientos de stock | no publicado (interno 8083) |
| `postgres` | PostgreSQL 16, una base por microservicio | 5433 (solo `127.0.0.1`) |

**Patrones aplicados:** API Gateway, Service Registry (Eureka), Circuit Breaker (Resilience4j), DTO + Service + Repository, Database per Service.

## Modelo de datos (turnos-service)

- `cliente` (**tabla A**)
- `barbero` (**tabla B**)
- `turno` (**tabla C**) → FK a `cliente`, `barbero` y `servicio`
- `horario_barbero` (**tabla D**) → FK a `barbero`
- `servicio` → catálogo de cortes y servicios

Inventario: `producto` y `movimiento_inventario` (FK a `producto`). Auth: `usuario`.

## Ejecución

Requisitos: Docker (Docker Desktop en Windows/macOS, Docker Engine + Compose en Linux).

```bash
docker compose up --build        # en instalaciones antiguas: docker-compose up --build
```

Luego abrir **http://localhost:3001**.

### Configuración y secretos

Las credenciales de la base de datos y la clave de firma de los JWT se leen de variables de entorno.
Sin configuración se usan valores de **desarrollo** (suficiente para probar el proyecto). Para usar
valores propios:

```bash
cp .env.example .env     # editar DB_PASSWORD, JWT_SECRET y, si se desea, los puertos
docker compose up --build
```

`.env` está en `.gitignore`; solo se versiona `.env.example`. Los puertos del host también se
pueden cambiar así (`GATEWAY_PORT`, `FRONTEND_PORT`, `POSTGRES_PORT`).

### Seguridad de red

Solo el **frontend (3001)** y el **API Gateway (8090)** están publicados para toda la red. Los
microservicios `auth`, `turnos` e `inventario` no publican puertos: solo son alcanzables dentro de
la red de Docker, de modo que toda petición pasa por el gateway, que valida el JWT y los roles.
PostgreSQL (5433) y el panel de Eureka (8761) quedan enlazados a `127.0.0.1`.

Para reiniciar los datos de prueba: `docker compose down -v`.

### Usuarios de prueba

| Rol | Usuario | Contraseña |
|---|---|---|
| Administrador | `admin` | `admin123` |
| Barbero | `andres` | `barbero123` |
| Cliente | `santiago` | `cliente123` |

### Documentación de la API (Swagger)

Como los microservicios no publican puertos, para ver Swagger se levanta el sistema con el
override de desarrollo, que los expone solo en `127.0.0.1`:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build
```

- Auth: http://localhost:8081/swagger-ui.html
- Turnos: http://localhost:8082/swagger-ui.html
- Inventario: http://localhost:8083/swagger-ui.html
- Eureka: http://localhost:8761 (disponible siempre, solo desde la propia máquina)

> Estos puertos no tienen autenticación: usar únicamente en desarrollo.

### Pruebas unitarias (JUnit 5 + Mockito)

Cada microservicio tiene sus pruebas unitarias en `src/test`: reglas de agenda, permisos por rol,
máquina de estados, stock, compensación del registro, fallback del Circuit Breaker, JWT y
autorización del gateway (224 pruebas en total). No necesitan base de datos ni red.

```bash
cd turnos-service && mvn test          # igual para auth-service, inventario-service y api-gateway
```

Sin Maven instalado, con Docker (desde la raíz del repositorio):

```bash
docker run --rm -v "$PWD/turnos-service":/app -v corebarber-m2:/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn -B test
```

> Los `Dockerfile` compilan con `-DskipTests` para acelerar el despliegue; las pruebas se ejecutan aparte.

### Prueba automática de la API

Con el sistema levantado (79 comprobaciones: autenticación, seguridad por rol, reglas de agenda, permisos del barbero,
comunicación con inventario, CRUD de servicios, clientes, barberos, horarios, productos y usuarios, y registro).

```bash
./scripts/smoke-test.sh                          # Linux, macOS o Git Bash (requiere bash y curl)
./scripts/smoke-test.sh http://localhost:8080    # otro puerto de gateway
```

```powershell
powershell -ExecutionPolicy Bypass -File scripts/smoke-test.ps1    # Windows (PowerShell)
```

El script termina con código 0 si todo pasa, 1 si alguna prueba falla y 2 si el sistema no responde.

### Prueba de concurrencia

```bash
./scripts/concurrency-test.sh
```

Lanza peticiones simultáneas y verifica que: (1) de varios clientes que reservan el mismo hueco de un
barbero solo uno lo consigue, (2) un mismo cliente no obtiene turnos solapados con barberos distintos, y
(3) varios registros con el mismo usuario crean una sola cuenta sin dejar clientes huérfanos. La agenda
se protege con bloqueos pesimistas por fila (barbero y cliente) y el registro compensa con una
eliminación si falla tras crear el cliente.

### Prueba del Circuit Breaker

```bash
./scripts/circuit-breaker-test.sh
```

Apaga `inventario-service` con docker compose y verifica que `turnos-service` responde 503 con un
mensaje claro (nunca una lista vacía engañosa), que tras unos fallos el circuito se abre y responde al
instante, y que al volver inventario las ventas se reanudan. Lo reinicia al terminar. Dura ~1 minuto.
Cada ejecución deja datos de prueba; para restablecerlos: `docker compose down -v`.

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
- El barbero ve toda la agenda, pero solo edita, cambia de estado y registra ventas en **sus propios** turnos;
  puede crear turnos para cualquier barbero. Reasignar un turno a otro barbero es tarea del administrador.
- Las ventas descuentan stock; no se permite vender sin stock suficiente.

## Desarrollo local sin Docker

```bash
docker compose up -d postgres discovery-server
cd turnos-service && mvn spring-boot:run      # igual para auth, inventario y api-gateway
cd frontend && npm install && npm run dev     # http://localhost:5173
```
