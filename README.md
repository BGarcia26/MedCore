Descripcion:
MedCore es un ecosistema de microservicios diseñado para la gestión integral de un centro médico u hospitalario. El sistema permite administrar de forma modular procesos críticos como: inventario de insumos, gestión de usuarios, categorías, control de lotes, movimientos, mermas, episodios clínicos, alertas y reportes. La arquitectura busca el desacoplamiento de los módulos para garantizar escalabilidad y mantenimiento eficiente mediante Spring Boot, Eureka para el descubrimiento de servicios y un API Gateway para la gestión centralizada de peticiones.

Estudiantes:
-Benjamín García
-Nicolas Lara

## Diagrama general de arquitectura

![Arquitectura MedCore](docs/arquitectura/MedCore_arquitectura.png)

Fuente editable en draw.io: [`docs/arquitectura/MedCore_arquitectura.drawio`](docs/arquitectura/MedCore_arquitectura.drawio). Se abre en https://app.diagrams.net o en draw.io Desktop.

## Organización del código y buenas prácticas

- **Capas por microservicio:** `controller` (REST) → `service` (reglas de negocio) → `repository` (Spring Data JPA) → `model` (entidades), más `dto`, `client` (Feign) y `exception`.
- **Manejo de errores uniforme:** cada servicio tiene un `@RestControllerAdvice` (`ManejadorGlobalErrores`). Todas las respuestas de error usan el mismo JSON:

  ```json
  { "timestamp": "...", "status": 400, "error": "Bad Request",
    "mensaje": "Los datos enviados no son válidos", "path": "/api/v1/insumos",
    "campos": { "nombre": "El nombre es obligatorio" } }
  ```

  | Situación | Código |
  |---|---|
  | Recurso creado | 201 Created + header `Location` |
  | Datos inválidos (`@Valid`), JSON mal formado o id con tipo incorrecto | 400 |
  | Regla de negocio (stock insuficiente, insumo o médico inexistente) | 400 |
  | Sin `X-API-KEY` en el gateway | 401 |
  | Id o ruta inexistente | 404 |
  | Valor duplicado (por ejemplo, el nombre de una categoría) | 409 |
  | Microservicio dependiente caído | 503 |
- **Relaciones JPA:** en `ms-episodios`, una atención (`Episodio`) usa varios insumos (`DetalleEpisodio`). Es una relación `@OneToMany(mappedBy = "episodio", cascade = ALL, orphanRemoval = true)` ↔ `@ManyToOne` con la FK `id_episodio`. Entre microservicios no hay relaciones JPA: cada uno es dueño de sus tablas y se referencian por id, validando con Feign.
- **Git:** `main` (lo desplegado) ← `develop` (integración) ← `feature/*` (una rama por cambio), con Pull Requests y commits descriptivos.

Listado de Microservicios:
Servicio    ,   Puerto  ,    Descripción
ms-gateway  ,   8080    ,   Punto único de entrada (API Gateway).
ms-insumos  ,   8081    ,   Gestión y stock de insumos médicos.
ms-usuarios ,   8082    ,   Gestión de personal y pacientes.
ms-categorias,  8083    ,   Clasificación de los recursos.
ms-lotes    ,   8084    ,   Control de lotes de productos.
ms-movimientos, 8085    ,   Registro de entradas y salidas.
ms-mermas   ,   8086    ,   Gestión de pérdidas y vencimientos.
ms-episodios,   8087    ,   Registro de atenciones clínicas.
ms-alertas,     8088    ,   Notificaciones de stock bajo o vencimientos.
ms-reportes,    8089    ,   Generación de informes (JasperReports).
ms-eureka,      8761    ,   Servidor de descubrimiento de servicios.

URL:
ms-gateway:https://ms-gateway-8h9r.onrender.com/
ms-eureka:https://eureka-etr2.onrender.com/
Insumos:https://ms-insumos.onrender.com/swagger-ui/index.html
Usuarios:https://ms-usuarios-0tqx.onrender.com/swagger-ui/index.html
Categorias:https://ms-categorias-2ac1.onrender.com/swagger-ui/index.html
Lotes:https://ms-lotes.onrender.com/swagger-ui/index.html
Movimientos:https://ms-movimientos.onrender.com/swagger-ui/index.html
Mermas:https://ms-mermas.onrender.com/swagger-ui/index.html
Episodios:https://ms-episodios.onrender.com/swagger-ui/index.html
Alertas:https://ms-alertas.onrender.com/swagger-ui/index.html


--En nuestro caso lo dejamos habilitado solo para despliegue remoto en render con BD en Aiven que es gratuita

Despliegue Remoto (Producción en Render)
El proyecto está diseñado para desplegarse mediante un Blueprint en Render, utilizando una base de datos externa (Aiven) para garantizar la persistencia.

Configuración de Base de Datos:

En Render, cada microservicio debe tener configuradas las siguientes Variables de Entorno (Environment Variables) que apuntan a tu instancia de Aiven:

SPRING_DATASOURCE_URL: jdbc:mysql://<HOST_AIVEN>:3306/<NOMBRE_BD>

SPRING_DATASOURCE_USERNAME: <usuario>

SPRING_DATASOURCE_PASSWORD: <password>

Despliegue Automático:

Conecta tu repositorio de GitHub a Render.

Crea un nuevo servicio tipo "Blueprint".

Render leerá automáticamente el archivo render.yaml y desplegará todos los microservicios en la nube.

Registro y Descubrimiento:

Una vez que el servicio de Eureka (ms-eureka) esté arriba, los microservicios se registrarán automáticamente utilizando la variable EUREKA_CLIENT_SERVICEURL_DEFAULTZONE configurada en Render.


-- Despliegue Local (Entorno de Desarrollo)

Para ejecutar este proyecto en un entorno local y realizar pruebas, siga los siguientes pasos:

 1. Requisitos Previos
 **Java 21** instalado en el sistema (`JAVA_HOME` configurado).
 Servidor local de base de datos **MySQL** (Se recomienda **Laragon** o XAMPP).
Herramienta de pruebas de API Postman.

 2. Configuración de Base de Datos
1. Inicie su servidor MySQL local (por ejemplo, inicie Laragon y asegúrese de que MySQL corra en el puerto `3306`).
2. Cree una base de datos vacía llamada `db_medcore`.
   *(Nota: Hibernate se encargará de crear las tablas automáticamente gracias a la propiedad `ddl-auto=update`).*

 3. Descarga y Ejecución
Para evitar conflictos con variables de entorno globales, el proyecto cuenta con un script automatizado que inyecta Java 21 y levanta los servicios en el orden correcto.

1. Clone este repositorio:
   ```bash
   git clone https://github.com/BGarcia26/MedCore.git   cd MedCore
   ```
2. Ejecute `iniciar-todos.bat` (levanta Eureka, ms-insumos, ms-usuarios y el gateway).

---

## Contenedores Docker (entorno local)

Cada microservicio tiene un `Dockerfile` multi-etapa:

| Buena práctica | Cómo se aplica |
|---|---|
| Imagen liviana | Compila con `maven:3.9-eclipse-temurin-21-alpine` y ejecuta solo con `eclipse-temurin:21-jre-alpine` (sin JDK ni Maven en la imagen final). |
| Caché de capas | Se copia primero `pom.xml` y se ejecuta `mvn dependency:go-offline`; si solo cambia el código, las dependencias no se vuelven a descargar. |
| Seguridad | El proceso corre con el usuario sin privilegios `medcore` (no root). Sin contraseñas en la imagen. |
| Contexto mínimo | `.dockerignore` excluye `target/`, `.git`, IDE, wrappers, etc. |
| Salud | `HEALTHCHECK` contra `/actuator/health`; Docker/Swarm reemplazan contenedores que no responden. |
| JVM en contenedor | `-XX:MaxRAMPercentage=75` respeta el límite de memoria del contenedor. |

```powershell
copy .env.example .env      # definir DB_PASSWORD y MEDCORE_API_KEY
docker compose up -d --build
docker compose ps
```

- Eureka: http://localhost:8761
- Gateway: http://localhost:8080/api/v1/insumos (header `X-API-KEY`)
- Cada microservicio también es accesible directo en local (8081–8089), por ejemplo http://localhost:8081/swagger-ui.html

---

## API Gateway (ms-gateway)

- Único punto de entrada: enruta `/api/v1/{insumos|usuarios|categorias|lotes|movimientos|mermas|episodios|alertas|reportes}/**` al microservicio correspondiente, que encuentra en Eureka.
- **Balanceo de carga**: usa Spring Cloud LoadBalancer (`lb()`) con las instancias registradas en Eureka. En Swarm, cada réplica se registra con el alias DNS de su servicio (por ejemplo `ms-insumos`), así que la VIP de Swarm reparte las peticiones solo entre réplicas sanas.
- **Protección del backend**: `ApiKeyFilter` exige el header `X-API-KEY` en cada petición.
  - Sin clave o con una clave incorrecta responde `401 Unauthorized`.
  - Si el gateway no tiene clave configurada, rechaza todo (falla cerrado).
  - Solo `/actuator/health` es público.
- La clave se entrega por la variable `MEDCORE_API_KEY` (en local o en Render) o como Docker secret (en Swarm). Nunca se escribe en el repositorio.
- En Swarm, los microservicios **no publican puertos**: desde fuera del clúster solo se accede a través del gateway.

```bash
curl -i http://localhost:8080/api/v1/insumos                          # 401
curl -i -H "X-API-KEY: <tu-clave>" http://localhost:8080/api/v1/insumos  # 200
```

---

## Docker Swarm (clúster)

Archivos:

| Archivo | Para qué sirve |
|---|---|
| `docker-stack.yml` | Definición del stack: red overlay, réplicas, límites de recursos, actualizaciones sin caída, secrets. |
| `scripts/swarm/01-init-swarm.sh` | Inicializa el swarm, crea los secrets `db_password` y `api_key`, y muestra los comandos para unir nodos. |
| `scripts/swarm/02-build-images.sh` | Construye (y opcionalmente publica con `--push`) las 11 imágenes. |
| `scripts/swarm/03-deploy-stack.sh` | `docker stack deploy` del stack `medcore`. |
| `scripts/swarm/scale.sh` | Escala un servicio hacia arriba o hacia abajo y muestra en qué nodo quedó cada réplica. |
| `scripts/swarm/load-test.sh` | Envía N peticiones al gateway para comprobar que el sistema responde mientras se escala. |
| `scripts/swarm/04-remove-stack.sh` | Elimina el stack. |

> En Windows, ejecute los scripts desde **Git Bash** con Docker Desktop encendido.

### 1. Crear el clúster (nodo manager)

```bash
./scripts/swarm/01-init-swarm.sh            # o: ./scripts/swarm/01-init-swarm.sh <IP_DEL_MANAGER>
```

El script imprime la API key generada (guárdela para Postman) y los comandos `docker swarm join`.

### 2. Añadir nodos

En cada nodo **worker** se ejecuta el comando que imprimió el script, por ejemplo:

```bash
docker swarm join --token SWMTKN-1-xxxx-worker 192.168.1.10:2377
```

Para un **manager** adicional se usa el token de manager. Para obtener los tokens otra vez:

```bash
docker swarm join-token worker
docker swarm join-token manager
docker node ls                               # verificar los nodos (solo en un manager)
docker node promote <nodo>                   # convertir un worker en manager
docker node update --availability drain <nodo>   # sacar un nodo para mantención
```

Requisitos de red entre nodos: TCP 2377 (gestión), TCP/UDP 7946 (descubrimiento entre nodos) y UDP 4789 (red overlay).
Para probar varios nodos sin tener varias máquinas, se puede usar https://labs.play-with-docker.com o máquinas EC2.

### 3. Construir imágenes y desplegar

Con **un solo nodo** (Docker Desktop), las imágenes locales son suficientes:

```bash
./scripts/swarm/02-build-images.sh
./scripts/swarm/03-deploy-stack.sh
docker stack services medcore
```

Con **varios nodos**, los workers tienen que descargar las imágenes desde un registry:

```bash
docker login
REGISTRY=docker.io/<usuario> ./scripts/swarm/02-build-images.sh --push
REGISTRY=docker.io/<usuario> ./scripts/swarm/03-deploy-stack.sh
```

Para monitorear: Eureka en http://localhost:8761 y el visualizer en http://localhost:8090, que muestra qué contenedor corre en qué nodo.

### 4. Escalar

```bash
./scripts/swarm/scale.sh ms-insumos 4        # escalar hacia arriba
MEDCORE_API_KEY=<clave> ./scripts/swarm/load-test.sh 200 /api/v1/insumos
./scripts/swarm/scale.sh ms-insumos 1        # escalar hacia abajo
```

### Decisiones técnicas del clúster

| Requisito | Decisión |
|---|---|
| **Escalabilidad** | Los microservicios no guardan estado (el estado está en MySQL), así que se pueden replicar libremente. `ms-insumos` parte con 2 réplicas porque es el servicio que más consultan los demás. Cada réplica se registra en Eureka con el alias DNS del servicio (`EUREKA_INSTANCE_HOSTNAME=ms-insumos`) y un ID único por tarea. El gateway llama a ese nombre y la VIP de Swarm balancea entre réplicas *healthy*. Así, una réplica nueva solo recibe tráfico cuando pasa su healthcheck, y una que se apaga sale del balanceo al instante, sin esperar a que expire su registro en Eureka. Se probó escalando `ms-insumos` de 1 a 4 réplicas y de 4 a 1 con carga en curso: 600 de 600 peticiones OK. Los límites `cpus: 1.0` y `memory: 512M` evitan que un servicio acapare el nodo. |
| **Disponibilidad** | El gateway tiene 2 réplicas y el routing mesh de Swarm publica el puerto 8080 en todos los nodos. `restart_policy` junto con `HEALTHCHECK` hacen que se recreen los contenedores caídos o *unhealthy*. Las actualizaciones usan `order: start-first` (la réplica nueva arranca antes de bajar la antigua) y `failure_action: rollback`. Para tolerar la caída de un manager se recomiendan 3 managers (quórum Raft). |
| **Mantenibilidad** | Un único `docker-stack.yml` con anclas YAML (`x-ms-env`, `x-deploy`) evita repetir configuración. Las versiones de imagen se parametrizan con `REGISTRY` y `TAG`. Los secrets se gestionan con `docker secret`, sin claves en el repositorio. Hay scripts para cada operación. |
| **Seguridad** | Red overlay interna. Solo se publican el gateway (8080), el panel de Eureka (8761) y el visualizer (8090). Los contenedores corren como usuario no root. |
| **Datos** | MySQL queda fijo en el nodo manager (`placement`) porque su volumen es local a ese nodo. En producción se usaría una BD administrada (Aiven o RDS). |
| **Conexiones a BD** | Pool Hikari de 5 conexiones por réplica y `max_connections=300` en MySQL. Durante una actualización `start-first` conviven réplicas viejas y nuevas, y sin este ajuste MySQL rechaza conexiones (*Too many connections*). La app usa el usuario `medcore`, con permisos solo sobre `db_medcore`, nunca `root`. |
| **Arranque** | Swarm no respeta `depends_on`. Si un servicio arranca antes que MySQL o Eureka, falla, y `restart_policy` lo reintenta hasta que la dependencia está lista. El healthcheck tiene `start_period: 240s` porque al iniciar el clúster completo todas las JVM compiten por CPU. |

---

## Arquitectura en AWS (AWS Academy Learner Lab)

```
                         Internet
                            │  :8080 (X-API-KEY)
               ┌────────────▼─────────────── VPC por defecto ─────────────────────┐
               │  EC2 medcore-swarm-manager (t3.large, Elastic IP)                 │
               │    ms-gateway ×2 · eureka · MySQL · servicios …                   │
               │           ▲ overlay medcore-net (2377/7946/4789 solo entre nodos)  │
               │  EC2 medcore-swarm-worker (t3.medium)                             │
               │    réplicas de ms-insumos, ms-usuarios, …                         │
               └───────────────┬──────────────────────────────▲────────────────────┘
                 ms-insumos    │ SendMessage (rol LabRole)     │ POST /api/v1/alertas
                               ▼                               │
                  SQS medcore-alertas-stock ──► Lambda medcore-procesar-alerta ──► SNS ──► correo
                               └─(3 fallos)─► DLQ
```

- **Imágenes**: GHCR (`ghcr.io/<owner>/medcore/<servicio>`), publicadas por el pipeline.
- **Credenciales AWS en los contenedores**: las instancias usan `LabInstanceProfile`, así que `ms-insumos` publica en SQS con el rol de la máquina, sin claves en archivos ni en variables. Para que los contenedores puedan leer ese rol, IMDSv2 está configurado con *hop limit* 2.
- **Puertos públicos**: 8080 (gateway), 8761 (panel de Eureka), 8090 (visualizer) y 22 (SSH con llave, para el pipeline). Los puertos de Swarm solo se abren entre nodos del mismo security group.
- **Por qué no Render**: en el plan gratuito de Render los servicios no pueden comunicarse por la red privada, así que el gateway no llega a los microservicios registrados en Eureka. `render.yaml` se conserva como referencia de la EP2, con `autoDeploy: false`.

Scripts (idempotentes):

| Script | Qué hace |
|---|---|
| [`infra/aws/ec2-swarm.sh`](infra/aws/ec2-swarm.sh) | Crea o arranca el security group, las 2 instancias EC2 (Amazon Linux 2023 con Docker) y la Elastic IP del manager. |
| [`infra/aws/provision.sh`](infra/aws/provision.sh) | Llama a `ec2-swarm.sh` y crea la cola SQS y su DLQ, el tópico SNS y la Lambda con su disparador. Configura la Lambda con `GATEWAY_URL=http://<elastic-ip>:8080`. |
| [`infra/aws/deploy-swarm.sh`](infra/aws/deploy-swarm.sh) | Por SSH: `swarm init`, une el worker, crea los secrets, ejecuta `docker stack deploy` y prueba el gateway (200 con clave, 401 sin clave). |

Despliegue manual desde tu PC, en Git Bash, con AWS CLI y las credenciales del lab:

```bash
cd serverless/procesar-alerta && ./mvnw package && cd ../..
export MEDCORE_API_KEY=<clave> DB_PASSWORD=<clave>
bash infra/aws/provision.sh
source infra/aws/.outputs.env          # MANAGER_IP, WORKER_IP, SQS_QUEUE_URL
SSH_KEY=~/Downloads/labsuser.pem REGISTRY=ghcr.io/bgarcia26/medcore bash infra/aws/deploy-swarm.sh
```

> Cuando se cierra la sesión del Learner Lab, las instancias se detienen. Al volver a ejecutar el pipeline (o `ec2-swarm.sh`), se inician de nuevo. La Elastic IP no cambia, y Swarm recupera el stack desde el disco.

---

## Pipeline CI/CD (GitHub Actions)

Archivo: [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml)

```
push / PR ─► changes ─┬─► build-test (matriz) ─► docker (GHCR + Trivy) ─────────────┐
                      └─► lambda-test ─► provision-aws (EC2, SQS, SNS, Lambda) ──────┴─► deploy-swarm ─► prueba del gateway
```

| Etapa | Qué hace | Cuándo corre |
|---|---|---|
| `changes` | Detecta qué microservicios cambiaron en el commit, para procesar solo esos. Si cambia el pipeline se procesan todos. | Siempre |
| `build-test` | `mvn verify` por microservicio, en paralelo (compila y ejecuta los tests JUnit con H2). Publica los reportes de surefire como artefactos. | Todo push y PR |
| `lambda-test` | Compila y testea la Lambda, y genera el jar que se despliega. | Si cambia `serverless/` o `infra/`, y siempre en `main` |
| `docker` | Construye la imagen y la publica en GHCR como `ghcr.io/<owner>/medcore/<servicio>`, con el tag del **SHA del commit** y `latest`. La escanea con Trivy para buscar vulnerabilidades. | Solo `main` |
| `provision-aws` | Ejecuta [`infra/aws/provision.sh`](infra/aws/provision.sh): clúster EC2, cola SQS y DLQ, SNS, y Lambda con su disparador. Es idempotente: lo que ya existe solo se actualiza. | Solo `main` |
| `deploy-swarm` | Ejecuta [`infra/aws/deploy-swarm.sh`](infra/aws/deploy-swarm.sh): despliega el stack en Swarm con `--resolve-image always`, así que solo se actualizan los servicios cuya imagen cambió (rolling update `start-first`). Después verifica el gateway: 200 con API key y 401 sin ella. | Solo `main` |

**Trazabilidad**: cada imagen queda etiquetada con el SHA del commit y con la etiqueta OCI `revision`. Cada deploy aparece en el environment `produccion` de GitHub, con la URL del gateway. El resumen de cada ejecución lista los recursos AWS y el estado de los servicios.

### Secrets y variables (Settings → Secrets and variables → Actions)

| Nombre | Tipo | De dónde sale |
|---|---|---|
| `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN` | Secret | AWS Academy → Learner Lab → *Start Lab* → *AWS Details* → *AWS CLI: Show*. **Caducan cada ~4 horas**: hay que actualizarlos antes de cada ejecución. |
| `EC2_SSH_KEY` | Secret | AWS Details → *SSH key: Download PEM*. Se pega el contenido completo de `labsuser.pem`. |
| `DB_PASSWORD` | Secret | Contraseña de MySQL del clúster, la que tú elijas. |
| `MEDCORE_API_KEY` | Secret | Clave `X-API-KEY` del gateway, la que tú elijas. También la usa la Lambda. |
| `ALERT_EMAIL` | Variable (opcional) | Correo que recibe las alertas por SNS. Hay que confirmar la suscripción desde el correo. |

### Ejecutarlo

- Automático: `git push` a `main`.
- Manual: pestaña **Actions** → *CI-CD MedCore* → *Run workflow*, indicando `todos` o una lista de servicios, por ejemplo `ms-insumos,ms-gateway`.

---

## Cola SQS y función serverless (alertas de stock bajo)

**Requerimiento:** cuando una salida de stock deja un insumo en su mínimo o por debajo, se debe generar una alerta y avisar a bodega **de forma asíncrona**, sin retrasar ni hacer fallar el registro del movimiento.

```
Cliente ─► ms-gateway ─► ms-movimientos ─(Feign)─► ms-insumos ──(productor)──► AWS SQS medcore-alertas-stock
                                                                                    │ disparador          └─► DLQ (3 fallos)
                                                                                    ▼
                                                              AWS Lambda medcore-procesar-alerta (consumidor)
                                                                 ├─► ms-gateway ─► ms-alertas  (registra la alerta)
                                                                 └─► SNS medcore-alertas ─► correo
```

| Pieza | Dónde |
|---|---|
| Productor | `ms-insumos`: `InsumoService.actualizarStock` publica un evento `STOCK_BAJO` cuando el stock **cruza** el mínimo, para no repetir la alerta en cada salida posterior. Si no se define `SQS_QUEUE_URL`, el evento solo queda en el log. |
| Cola | SQS `medcore-alertas-stock`: long polling de 20 s, visibility timeout de 60 s y DLQ después de 3 intentos. |
| Consumidor (FaaS) | [`serverless/procesar-alerta`](serverless/procesar-alerta/README.md): Lambda en Java 21 con *partial batch response*. |
| Provisión | [`infra/aws/provision.sh`](infra/aws/provision.sh): idempotente, lo ejecuta el pipeline. |

Prioridad de la alerta: **CRITICA** si el stock queda en 0, **ALTA** si queda bajo la mitad del mínimo y **MEDIA** en el resto de los casos.

Para activar el productor en `docker compose` o en Swarm, define en `.env` (o en el entorno de quien ejecuta `03-deploy-stack.sh`) las variables `SQS_QUEUE_URL` y `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` y `AWS_SESSION_TOKEN` del Learner Lab.

**Corrección de la EP2:** los clientes Feign usaban `name = "ms-insumos"`, pero en Eureka el servicio se registra como `msinsumos`, y además les faltaba la ruta base `/api/v1/insumos`. Por eso ninguna llamada entre microservicios funcionaba. Ahora usan `@FeignClient(name = "msinsumos", path = "/api/v1/insumos")`, y lo mismo para `msusuarios`.
