# IXEL — La Tejedora de la Estructura Viva

> IXEL es la deidad que habita en los cimientos. Su función no es crear la materia, sino asegurar que la estructura no colapse.

IXEL es un sistema de inteligencia de código que construye, mantiene y audita un grafo vivo de dependencias de cualquier proyecto Kotlin. Detecta inconsistencias estructurales, rastrea cambios entre snapshots y expone todo vía API REST consumible desde Android (MNEMO) o cualquier otra herramienta del ecosistema.

---

## Estructura del monorepo

```
/ixel
  /apps
    /api                  # Backend Ktor — expone la API REST
    /android-viewer       # App Android — visor del grafo
  /libs
    /contracts            # Modelos de dominio compartidos
    /indexer              # Motor de captura semántica (offline, sin IA)
    /ledger               # Libro contable — SQLite + Exposed
    /rules                # Motor de auditoría — 5 reglas base
    /explain              # Capa IA opcional — nunca el cimiento
  /sample-repos
    /kotlin-demo          # Repo de prueba con issues intencionales
  /.github/workflows      # CI backend + CI Android
```

---

## Requisitos

- JDK 17+
- Android SDK 34 (para el visor)
- Docker (opcional, para despliegue)

---

## Levantar el backend local

```bash
# Clonar y compilar
git clone https://github.com/Dreiz0x/ixel.git
cd ixel
./gradlew :apps:api:run

# Verificar que levantó
curl http://localhost:8080/health
# {"status":"ok","version":"0.1.0","timestamp":...}
```

## Levantar con Docker

```bash
docker-compose up --build

# Verificar
curl http://localhost:8080/health
```

---

## Uso básico — indexar un proyecto

```bash
# 1. Registrar e indexar un proyecto
curl -X POST http://localhost:8080/projects/ingest \
  -H "Content-Type: application/json" \
  -d '{"name": "kotlin-demo", "rootPath": "/ruta/al/repo"}'

# Responde con el projectId
# {"id": "abc-123", "name": "kotlin-demo", ...}

# 2. Indexar
curl -X POST http://localhost:8080/projects/abc-123/index

# 3. Ver el grafo
curl http://localhost:8080/projects/abc-123/graph

# 4. Ver issues detectados
curl http://localhost:8080/projects/abc-123/issues

# 5. Ver balance
curl http://localhost:8080/projects/abc-123/balance

# 6. Ver diff entre snapshots
curl http://localhost:8080/projects/abc-123/diff
```

---

## Endpoints disponibles

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| GET | `/health` | Estado del servidor |
| GET | `/projects` | Listar todos los proyectos |
| POST | `/projects/ingest` | Registrar nuevo proyecto |
| GET | `/projects/{id}` | Detalle de un proyecto |
| POST | `/projects/{id}/index` | Indexado completo |
| POST | `/projects/{id}/reindex` | Reindexado incremental |
| GET | `/projects/{id}/graph` | Grafo completo (símbolos + relaciones) |
| GET | `/projects/{id}/tree` | Árbol de archivos con símbolos |
| GET | `/projects/{id}/issues` | Issues detectados por el motor de reglas |
| GET | `/projects/{id}/diff` | Diff entre snapshot actual y anterior |
| GET | `/projects/{id}/balance` | Resumen del estado del libro contable |

---

## Reglas de auditoría activas

| Regla | Severidad | Descripción |
|-------|-----------|-------------|
| `DECLARED_UNUSED` | INFO | Símbolo público declarado sin referencias |
| `UNRESOLVED_REFERENCE` | CRÍTICO | Referencia a símbolo no declarado en el proyecto |
| `API_SIGNATURE_CHANGED` | ADVERTENCIA | Firma de función cambió entre snapshots |
| `ORPHAN_FILE` | INFO | Archivo Kotlin sin símbolos declarados |
| `CYCLIC_DEPENDENCY` | ADVERTENCIA | Dependencia circular entre archivos |

---

## App Android

```bash
# Compilar APK debug
./gradlew :apps:android-viewer:assembleDebug

# El APK queda en:
# apps/android-viewer/build/outputs/apk/debug/

# Instalar en dispositivo/emulador
adb install apps/android-viewer/build/outputs/apk/debug/android-viewer-debug.apk
```

La app Android se conecta por defecto a `http://10.0.2.2:8080` (emulador → localhost).
Para dispositivo físico, cambia `IXEL_API_URL` en `local.properties`:

```properties
IXEL_API_URL=http://192.168.1.X:8080
```

---

## CI/CD

Dos workflows en `.github/workflows/`:

- **backend.yml** — ktlint → detekt → tests → build JAR → smoke test → Docker image
- **android.yml** — ktlint → Android lint → build debug APK → build release APK (en tags `vX.Y.Z`)

El criterio de salida de Fase 0 es: `./gradlew build` en CI pasa y se genera un APK.

---

## Variables de entorno

| Variable | Default | Descripción |
|----------|---------|-------------|
| `IXEL_PORT` | `8080` | Puerto del servidor |
| `IXEL_DB_PATH` | `ixel.db` | Ruta al archivo SQLite |

---

## Ecosistema

IXEL es una herramienta independiente que forma parte de un ecosistema mayor:

- **IXEL** — inteligencia estructural de código (este repo)
- **MNEMO** — gestión de proyectos, caos e historia — consume IXEL vía API
- **GÉNESIS** — motor de cosmogonía para crear identidad de productos

---

## Filosofía

> IXEL no analiza código desde afuera. Lo comprende desde adentro.
>
> La IA es el bardo que canta sobre la ciudad — IXEL es quien verifica que el puente es firme antes de que el bardo lo cruce.

La capa de IA (`libs/explain`) es **opcional**. Si falla o no está disponible, IXEL sigue indexando, auditando y respondiendo. El grafo siempre es la verdad. La IA solo explica lo que el grafo ya sabe.

---

*IXEL v0.1.0 — La Tejedora de la Estructura Viva*
