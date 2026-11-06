# Los Queens Agro

Microservicio backend para gestionar información agrícola. Está desarrollado con Spring Boot y WebFlux, con persistencia reactiva en MongoDB y SQL Server mediante R2DBC.

## Tecnologías

- Java 25 y Spring Boot 3.5
- Spring WebFlux
- MongoDB Reactive
- SQL Server con R2DBC
- Maven Wrapper
- Kubernetes (manifiestos por entorno en `manifest-*/`)

## Requisitos

- Java 25 para ejecutar localmente
- MongoDB y SQL Server accesibles desde la aplicación
- Para Kubernetes: Docker, Minikube y `kubectl`

## Ejecución local

La aplicación lee su configuración de variables de entorno. Los valores predeterminados están en [`application.yaml`](src/main/resources/application.yaml).

| Variable | Valor predeterminado |
| --- | --- |
| `SERVER_PORT` | `8081` |
| `MONGO_URI` | `mongodb://localhost:27017` |
| `MONGO_DATABASE` | `losqueensagro_db` |
| `SQL_SERVER_HOST` | `localhost` |
| `SQL_SERVER_PORT` | `1433` |
| `SQL_SERVER_DATABASE` | `losqueens_db` |
| `SQL_SERVER_USERNAME` | `sa` |
| `SQL_SERVER_PASSWORD` | Configurado en `application.yaml` |

Configura `SQL_SERVER_PASSWORD` y las demás credenciales mediante variables de entorno antes de ejecutar; no uses credenciales de ejemplo en entornos compartidos o de producción.

Con MongoDB y SQL Server en ejecución:

```bash
./mvnw spring-boot:run
```

En Windows:

```bat
mvnw.cmd spring-boot:run
```

La API estará disponible en `http://localhost:8081`.

## Despliegue en Minikube

El repositorio contiene manifiestos separados por entorno en directorios `manifest-*`. Selecciona el directorio correspondiente a tu configuración y adapta los nombres de recursos y archivos en los comandos siguientes. Kubernetes no construye la imagen al aplicar los manifiestos: el Deployment debe apuntar a una imagen disponible en un registro o cargada en Minikube.

### 1. Iniciar y verificar Minikube

```bash
minikube start
minikube status
kubectl config current-context
```

Confirma que el contexto sea `minikube`. Si la aplicación depende de una base de datos externa, verifica que Minikube pueda conectarse a ella.

### 2. Preparar y aplicar los manifiestos

Define los datos de tu despliegue. Sustituye los valores de ejemplo por los nombres y rutas que declares en tus manifiestos:

```bash
NAMESPACE="mi-namespace"
DEPLOYMENT="mi-aplicacion"
SERVICE="mi-servicio"
MANIFEST_DIR="ruta/a/manifiestos"
```

Reemplaza esos valores genéricos por los nombres y la ruta que uses. El directorio debe contener los manifiestos de Namespace, Secret, ConfigMap, Deployment y Service. Ajusta el Deployment para que cargue la configuración que necesita la aplicación (por ejemplo, con `envFrom.configMapRef` y `envFrom.secretRef`). Los valores de configuración no llegan al contenedor solo por crear un ConfigMap o Secret: el Deployment debe referenciarlos.

Desde la raíz del repositorio, aplica los recursos en este orden:

```bash
kubectl apply -f "$MANIFEST_DIR/namespace.yaml"
kubectl apply -f "$MANIFEST_DIR/secret.yaml"
kubectl apply -f "$MANIFEST_DIR/configmap.yaml"
kubectl apply -f "$MANIFEST_DIR/deployment.yaml"
kubectl apply -f "$MANIFEST_DIR/service.yaml"
```

Los nombres de archivo (`namespace.yaml`, etc.) son ilustrativos; usa los nombres reales de tus manifiestos.

Espera a que el despliegue esté disponible y revisa los Pods:

```bash
kubectl rollout status "deployment/$DEPLOYMENT" -n "$NAMESPACE" --timeout=120s
kubectl get pods -n "$NAMESPACE"
```

Si un Pod no inicia, revisa sus logs:

```bash
kubectl logs "deployment/$DEPLOYMENT" -n "$NAMESPACE" --tail=200
```

### 3. Acceder a la API

Abre una terminal y mantén activo el reenvío del puerto:

```bash
kubectl port-forward "service/$SERVICE" 8081:8081 -n "$NAMESPACE"
```

El segundo puerto (`8081`) debe coincidir con el puerto declarado en el Service; cámbialo si tu manifiesto usa otro. En otra terminal, abre la documentación de la API en `http://localhost:8081/swagger-ui.html` o `http://localhost:8081/api-docs`. Detén el reenvío con `Ctrl+C`.

### Actualizar la imagen de la aplicación

Después de cambiar el código, construye una imagen con el Dockerfile del proyecto y etiquétala con el registro y versión que utilizarás:

```bash
docker build -f ruta/al/Dockerfile -t registro.example.com/grupo/aplicacion:1.0.0 .
docker push registro.example.com/grupo/aplicacion:1.0.0
```

Reemplaza la ruta del Dockerfile y la etiqueta por los valores de tu proyecto y registro. Actualiza `spec.template.spec.containers[].image` en el manifiesto del Deployment con esa misma etiqueta. Luego aplica el manifiesto y espera a que se complete la actualización:

```bash
kubectl apply -f "$MANIFEST_DIR/deployment.yaml"
kubectl rollout status "deployment/$DEPLOYMENT" -n "$NAMESPACE" --timeout=120s
```

### Seguridad de los manifiestos

Los valores de Kubernetes `Secret` codificados en Base64 no están cifrados. No guardes credenciales reales en manifiestos versionados; utiliza un mecanismo seguro de gestión de secretos y rota cualquier credencial que ya haya sido expuesta.

### Eliminar el despliegue

Cuando ya no necesites el entorno, elimina el namespace y los recursos que contiene:

```bash
kubectl delete namespace "$NAMESPACE"
```

## Compilar y probar

```bash
./mvnw test
```

Para compilar el paquete sin ejecutar pruebas:

```bash
./mvnw -DskipTests package
```

Las pruebas que inician el contexto de Spring requieren que MongoDB y SQL Server estén disponibles y configurados.

## Estructura principal

- `src/main/java/`: aplicación, controladores, servicios, modelos y repositorios
- `src/main/resources/`: configuración y plantillas
- `src/test/`: pruebas
- `csv/`: archivos CSV usados por la aplicación
- `dockerfile-*/`: Dockerfiles de despliegue
- `manifest-*/`: manifiestos de Kubernetes por entorno
