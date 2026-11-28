# Ayuda del proyecto

## Requisitos

- Java 25
- Maven Wrapper (incluido en el repositorio)
- MongoDB y SQL Server disponibles para las operaciones que los utilizan

## Compilar y probar

```bash
./mvnw clean verify
```

Iniciar la aplicación localmente:

```bash
./mvnw spring-boot:run
```

La configuración local se encuentra en `src/main/resources/application.yml` y permite
sobrescribir puertos, conexiones y credenciales mediante variables de entorno.

## Kubernetes

Los manifiestos de referencia están en `manifest/`. Antes de desplegar, crea el Secret
`aynara-nolazco-14-secret` en el namespace del manifiesto con las credenciales y los
parámetros de conexión necesarios. No guardes credenciales reales en el repositorio.
Aplica los recursos en este orden:

```bash
kubectl apply -f manifest/namespace.yaml
kubectl apply -f manifest/configmap.yaml
kubectl apply -f manifest/deployment.yaml
kubectl apply -f manifest/service.yaml
kubectl rollout status deployment/aynara-nolazco-14-deployment \
  -n aynara-nolazco-14-namespace --timeout=120s
```

Para acceder localmente a la API:

```bash
kubectl port-forward service/aynara-nolazco-14-service 8081:30002 \
  -n aynara-nolazco-14-namespace
```

Revisa `README.md` para las variables de configuración y las instrucciones completas.
