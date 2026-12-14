# 🚀 Quick Start — Sistema de Reservas de Viaje

Esta guía te ayudará a tener el sistema funcionando desde cero.

---

## 📋 Prerequisitos

Antes de comenzar, asegúrate de tener instalado:

- ☕ **Java 21** ([Descargar OpenJDK](https://openjdk.org/))
- 📦 **Maven 3.9+** ([Descargar Maven](https://maven.apache.org/))
- 🐳 **Docker** y **Docker Compose** ([Descargar Docker](https://www.docker.com/))

```bash
java --version    # Debe ser 21 o superior
mvn --version     # Debe ser 3.9 o superior
docker --version
```

**Puertos que deben estar libres:**

```
8080  — Camunda (Operate + Tasklist + REST unificados)

26500 — Zeebe gRPC
9080  — servicio-clientes
9081  — servicio-vuelos
9082  — servicio-hoteles
9083  — servicio-alquiler-coches
9084  — servicio-pagos
9090  — servicio-reservas (API principal)
```

---

## ⚠️ Paso obligatorio antes del primer arranque

`docker-compose-camunda.yml` requiere el archivo `connector-secrets.txt` para el servicio de Connectors. Este archivo **no está en el repositorio** (está en `.gitignore`). Créalo a partir de la plantilla incluida:

```bash
cp connector-secrets.txt.example connector-secrets.txt
```

Para desarrollo local puedes dejarlo con el contenido por defecto (vacío). Si usas Camunda Connectors con servicios externos (Slack, HTTP, etc.), añade las variables de entorno necesarias en ese archivo.

---

## 🚀 Arrancar el Sistema

### Primera vez (o tras cambios en el código)

```bash
./scripts/build-and-run.sh
```

Este script hace todo automáticamente:
1. 🌐 Crea la red Docker de Camunda
2. 🐳 Levanta Camunda Platform 8 (Zeebe, Operate, Tasklist)
3. ⏳ Espera a que Camunda esté listo (health check automático)
4. 🔧 Compila todos los microservicios con Maven
5. 🏗️ Construye las imágenes Docker
6. 🚀 Levanta todos los microservicios

**Tiempo estimado**: 3–5 minutos

### Reinicio rápido (sin recompilar)

```bash
./scripts/start.sh
```

Útil cuando el código no ha cambiado y las imágenes Docker ya existen.

> Para una referencia completa de todos los scripts disponibles, consulta [doc_scripts.md](doc_scripts.md).

---

## ✅ Verificar que Todo Funciona

```bash
# Camunda Operate
curl http://localhost:9600/actuator/health/readiness

# Microservicios
curl http://localhost:9090/actuator/health   # Reservas (API principal)
curl http://localhost:9080/actuator/health   # Clientes
curl http://localhost:9081/actuator/health   # Vuelos
curl http://localhost:9082/actuator/health   # Hoteles
curl http://localhost:9083/actuator/health   # Coches
curl http://localhost:9084/actuator/health   # Pagos
```

Todos deben devolver `{"status":"UP"}`.

**Interfaces web:**

| Componente | URL | Credenciales |
|-----------|-----|-------------|
| 📊 Camunda Operate | http://localhost:8080/operate | demo / demo |
| 📋 Camunda Tasklist | http://localhost:8080/tasklist | demo / demo |

---

## 🎯 Primera Reserva

> ⚠️ **La capa REST aún no está implementada.** El único punto de entrada disponible actualmente es **Camunda Tasklist**. Los endpoints `/api/Pagos` están planificados como trabajo futuro.

### Iniciar el proceso desde Camunda Tasklist

1. Abre http://localhost:8080/tasklist (demo/demo)
2. Click en **"Start Process"**
3. Selecciona **"proceso-principal"**
4. Rellena el formulario con los datos del cliente (ver [Datos de Prueba](#-datos-de-prueba) para IDs válidos)
5. Haz click en **"Start"**

### Completar el flujo (User Tasks)

Tras iniciar la reserva, el proceso se detiene en varias User Tasks que debes completar en Tasklist:

1. 📋 **Revisar Datos de Entrada** — revisa los datos del cliente
2. ✈️ **Revisar Reserva de Vuelo** — confirma los detalles del vuelo
3. 🏨 **Revisar Reserva de Hotel** — confirma los detalles del hotel
4. 🚗 **Revisar Reserva de Coche** — confirma los detalles del coche

---

## 🧪 Datos de Prueba

El sistema incluye datos precargados para facilitar las pruebas.

### Clientes Disponibles

Los IDs son UUIDs reales del script `data.sql` precargado en H2.

| clienteId | Nombre | Tarjeta | Estado |
|-----------|--------|---------|--------|
| `123e4567-e89b-12d3-a456-426655440000` | Juan Pérez García | ✅ Válida (VISA) | ACTIVO |
| `223e4567-e89b-12d3-a456-426655440001` | María López Martínez | ✅ Válida (MASTERCARD) | ACTIVO |
| `323e4567-e89b-12d3-a456-426655440002` | Carlos Rodríguez Sánchez | ✅ Válida (AMEX) | ACTIVO |
| `b23e4567-e89b-12d3-a456-426655440010` | Roberto Morales Gil | ✅ Válida | BLOQUEADO ❌ |
| `g23e4567-e89b-12d3-a456-426655440015` | Raquel Iglesias Márquez | ⌛ Expirada | ACTIVO |

### Escenarios por Monto

| Monto | Comportamiento esperado |
|-------|------------------------|
| `< 5000` | ✅ Reserva completada con éxito |
| `5000 – 10000` | ⚠️ Reserva confirmada con advertencia |
| `> 10000` | ❌ Pago rechazado → compensaciones automáticas (cancelación de vuelo, hotel y coche) |

### Escenarios de Error

| Caso | Configuración | Error BPMN | Resultado |
|------|--------------|------------|-----------|
| Cliente no existe | UUID inexistente (ej: `00000000-0000-0000-0000-000000000000`) | `ERROR_CLIENTE_NO_ENCONTRADO` | Proceso termina en error |
| Cliente bloqueado | `clienteId: b23e4567-e89b-12d3-a456-426655440010` | `ERROR_CLIENTE_BLOQUEADO` | Proceso termina en error |
| Tarjeta expirada | `clienteId: g23e4567-e89b-12d3-a456-426655440015` | `ERROR_TARJETA_INVALIDA` | Proceso termina en error |
| Pago rechazado | `monto: 15000` | `ERROR_PAGO_RECHAZADO` | Compensaciones automáticas |

---

## 📊 Monitorear el Proceso

### Camunda Operate (http://localhost:8080/operate)

Permite ver el progreso visual de cada instancia de proceso:

1. Abre http://localhost:8080/operate y haz login con demo/demo
2. Ve a **Processes → proceso-principal**
3. Haz click en una instancia activa para ver el flujo en tiempo real
4. Navega a los Call Activities para ver los subprocesos
5. En caso de incident, usa "Retry" para reintentarlo

### Ver Logs de un Microservicio

```bash
# Logs en tiempo real
docker-compose logs -f servicio-clientes
docker-compose logs -f servicio-reservas

# Últimas 100 líneas
docker-compose logs --tail=100 servicio-pagos

# Logs de Camunda
docker-compose -f docker-compose-camunda.yml logs -f zeebe
```

### Consolas H2 (Bases de Datos)

Cada microservicio expone su base de datos en http://localhost:908X/h2-console

| Servicio | URL | JDBC URL |
|---------|-----|----------|
| Clientes | http://localhost:9080/h2-console | `jdbc:h2:mem:cliente_db` |
| Vuelos | http://localhost:9081/h2-console | `jdbc:h2:mem:vuelos_db` |
| Hoteles | http://localhost:9082/h2-console | `jdbc:h2:mem:hoteles_db` |
| Coches | http://localhost:9083/h2-console | `jdbc:h2:mem:coches_db` |
| Pagos | http://localhost:9084/h2-console | `jdbc:h2:mem:pagos_db` |

Usuario: `sa` / Contraseña: (vacía)

---

## 🌐 Documentación API (Swagger)

### Camunda 8 REST API (disponible ahora)

Zeebe expone su propia Swagger UI con la API REST de orquestación de Camunda:

**URL**: http://localhost:8080/swagger-ui/index.html



**Pasos para usarla:**
1. Abre http://localhost:8080/swagger-ui/index.html

3. Ya puedes ejecutar peticiones directamente — en la configuración local Self-Managed con perfil `demo`, la autenticación está desactivada y los endpoints funcionan sin necesidad de token.

Esta API permite, entre otras cosas, iniciar instancias de procesos BPMN directamente sin pasar por Tasklist.

> 📖 Referencia oficial (Self-Managed): https://docs.camunda.io/docs/apis-tools/orchestration-cluster-api-rest/orchestration-cluster-api-rest-swagger/

---

### Microservicios

| Servicio | URL | Endpoints |
|---------|-----|-----|
| 🎯 Reservas | http://localhost:9090/swagger-ui.html | `POST /api/reservas/iniciar`: inicia una reserva |
| 👥 Clientes | http://localhost:9080/swagger-ui.html | `/dev/clientes/…`: utilidades de desarrollo para desbloquear clientes |

Vuelos, hoteles, coches y pagos no tienen API REST: trabajan solo como workers de Camunda.

---

## 🛑 Parar el Sistema

```bash
./scripts/stop-all.sh      # Para todo (microservicios + Camunda)
./scripts/stop.sh          # Para solo los microservicios (Camunda sigue activo)
```

---

## 📚 Próximos Pasos

- 🏗️ [Arquitectura Detallada](doc_arquitectura.md)
- 📊 [Procesos BPMN](doc_procesos_bpmn.md)
- 🛠️ [Microservicios](doc_microservicios.md)
- ⚙️ [Configuración](doc_configuracion.md)
- 🧪 [Testing](doc_testing.md)
- 🐳 [Deployment](doc_deployment.md)
- 📜 [Scripts disponibles](doc_scripts.md)
