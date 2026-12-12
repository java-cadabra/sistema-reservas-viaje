# 🔗 Enlaces de Desarrollo — Sistema de Reservas de Viaje

## Camunda Platform 8.9

| Herramienta | URL | Credenciales |
|---|---|---|
| **Operate** (monitorización de procesos) | http://localhost:8080/operate | demo / demo |
| **Tasklist** (tareas de usuario) | http://localhost:8080/tasklist | demo / demo |
| **Camunda REST API** | http://localhost:8080/v2 | demo / demo |
| **Camunda API Docs** (OpenAPI) | http://localhost:8080/swagger-ui/index.html | demo / demo |
| **Zeebe gRPC** | `localhost:26500` | — |
| **Management / Health** | http://localhost:9600/actuator/health | — |
| **Connectors** | http://localhost:8085 | — |
| **Elasticsearch** | http://localhost:9200 | — |

---

## Microservicios — Swagger UI

| Servicio | Puerto | Swagger UI | API Docs (JSON) |
|---|---|---|---|
| **Reservas** (orquestador) | 9090 | http://localhost:9090/swagger-ui.html | http://localhost:9090/v3/api-docs |
| **Clientes** | 9080 | http://localhost:9080/swagger-ui.html | http://localhost:9080/v3/api-docs |
| **Vuelos** | 9081 | http://localhost:9081/swagger-ui.html | http://localhost:9081/v3/api-docs |
| **Hoteles** | 9082 | http://localhost:9082/swagger-ui.html | http://localhost:9082/v3/api-docs |
| **Alquiler Coches** | 9083 | http://localhost:9083/swagger-ui.html | http://localhost:9083/v3/api-docs |
| **Pagos** | 9084 | http://localhost:9084/swagger-ui.html | http://localhost:9084/v3/api-docs |

---

## Microservicios — Consola H2

| Servicio | URL | JDBC URL |
|---|---|---|
| **Reservas** | http://localhost:9090/h2-console | `jdbc:h2:mem:reservas_db` |
| **Clientes** | http://localhost:9080/h2-console | `jdbc:h2:mem:cliente_db` |
| **Vuelos** | http://localhost:9081/h2-console | `jdbc:h2:mem:vuelos_db` |
| **Hoteles** | http://localhost:9082/h2-console | `jdbc:h2:mem:hoteles_db` |
| **Alquiler Coches** | http://localhost:9083/h2-console | `jdbc:h2:mem:coches_db` |
| **Pagos** | http://localhost:9084/h2-console | `jdbc:h2:mem:pagos_db` |

> Credenciales H2: usuario `sa`, contraseña vacía.

---

## APIs REST disponibles

### Servicio Reservas — `localhost:9090`

| Método | Endpoint | Descripción |
|---|---|---|
| `POST` | `/api/reservas/iniciar` | Inicia un nuevo proceso de reserva de viaje |

### Servicio Clientes — `localhost:9080` (Dev/Admin)

| Método | Endpoint | Descripción |
|---|---|---|
| `GET` | `/dev/clientes/atascados` | Lista clientes con estado atascado |
| `POST` | `/dev/clientes/{id}/reset-estado` | Resetea el estado de un cliente |

---

## Scripts útiles

```bash
./scripts/start.sh          # Arranca Camunda + microservicios (espera health check)
./scripts/build-all.sh      # Compila, construye imágenes Docker y arranca todo
./scripts/stop-all.sh       # Para microservicios y Camunda
./scripts/limpieza.sh       # Limpieza completa de Docker (contenedores, redes, caché)
./scripts/logs.sh <servicio> # Ver logs: clientes | vuelos | hoteles | coches | pagos | reservas
./scripts/reset-cliente.sh  # Resetea el estado de un cliente en desarrollo
./scripts/redeploy-bpmn.sh  # Redespliega los BPMNs en Camunda sin reconstruir imagen
```
