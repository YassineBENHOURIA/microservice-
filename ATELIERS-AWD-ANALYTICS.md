# Application des ateliers AWD au microservice Groupify `analytics-service`

Ce dossier est l'adaptation des ateliers fournis. Le service cible est **uniquement `analytics-service`** :
- Spring Boot 3.3.5 / Java 17, port 8085, nom Eureka `analytics-service`.
- MongoDB `analytics_db` (port hôte 27018), RabbitMQ (5672 / console 15672).
- Préfixe REST `/api/analytics`.
- API Gateway Groupify : port 8090, route `lb://analytics-service`.
- Keycloak : realm `groupify` (port 8180).

## 1. Ce qui est déjà présent dans le projet fourni

| Atelier | Adaptation Analytics | État |
|---|---|---|
| Workshop 1 – API REST | `AnalyticsController`, validation, codes HTTP, Swagger/OpenAPI | Présent |
| Eureka | Analytics est un client Eureka nommé `analytics-service` | Présent, healthcheck Eureka renforcé |
| Communication synchrone / OpenFeign | Analytics utilise des snapshots locaux alimentés par événements, plutôt que des appels bloquants à User/Course/Group | Choix architectural volontaire ; pas d'OpenFeign ajouté artificiellement |
| API Gateway | Route `/api/analytics/**` vers `lb://analytics-service`, sans `StripPrefix` | Intégrée dans `groupify-gateway/src/main/resources/application.yml` avec `lb://analytics-service` |
| Keycloak microservice | OAuth2 Resource Server, JWT Keycloak, rôles `TEACHER` et `ADMIN` | Présent ; issuer-uri clarifié |
| Keycloak Gateway | Le Gateway doit valider le JWT et transmettre le Bearer token au service | Configuration à appliquer dans le projet Gateway |
| RabbitMQ | Analytics consomme `profile.updated`, `group.formed`, `contribution.recorded`, `deliverable.submitted`, `badge.awarded` | Présent |
| Actuator / Observabilité | health, info, metrics, loggers, health MongoDB, statut Eureka | Complété |

## 2. Démarrage sous Windows

Depuis le dossier `analytics-service` (celui qui contient `docker-compose.analytics.yml`) :

```cmd
docker compose -f docker-compose.analytics.yml up -d --build
docker compose -f docker-compose.analytics.yml ps
```

Attendre que MongoDB, RabbitMQ et Eureka soient `healthy`. Vérifier :

- Eureka : http://localhost:8761
- Analytics health : http://localhost:8085/actuator/health
- Swagger : http://localhost:8085/swagger-ui/index.html
- OpenAPI JSON : http://localhost:8085/v3/api-docs
- RabbitMQ Management : http://localhost:15672 (identifiants locaux `guest` / `guest`)

Pour lancer le service depuis IntelliJ au lieu de Docker, lancer MongoDB et RabbitMQ seulement :

```cmd
docker compose -f docker-compose.analytics.yml up -d mongodb-analytics rabbitmq
```

Lancer `EurekaApplication`, puis `AnalyticsServiceApplication` avec :
```text
SPRING_PROFILES_ACTIVE=local
MONGODB_URI=mongodb://localhost:27018/analytics_db
EUREKA_ENABLED=true
EUREKA_URL=http://localhost:8761/eureka
ANALYTICS_MESSAGING_ENABLED=true
RABBITMQ_HOST=localhost
```

Le profil `local` est réservé au développement : il accepte les en-têtes `X-User-*`. Ne jamais l'utiliser en production.

## 3. Atelier REST / Swagger (Workshop 1)

Les endpoints réellement exposés sont :

| Méthode | Endpoint | Rôle | Résultat principal |
|---|---|---|---|
| GET | `/api/analytics/courses/{courseId}/balance` | TEACHER, ADMIN | 200 |
| GET | `/api/analytics/courses/{courseId}/engagement` | TEACHER, ADMIN | 200 |
| GET | `/api/analytics/promotions/{promotionId}/summary` | TEACHER, ADMIN | 200 |
| GET | `/api/analytics/reports` | TEACHER, ADMIN | 200 |
| POST | `/api/analytics/reports` | TEACHER, ADMIN | 202 |
| GET | `/api/analytics/reports/{id}/download` | TEACHER, ADMIN | 200 CSV, 409 si pas prêt |
| POST | `/api/analytics/contributions` | TEACHER, ADMIN | 201, 409 si eventId déjà traité |

Ouvrir Swagger et tester au minimum :
1. `GET /api/analytics/courses/1/balance`
2. `GET /api/analytics/courses/1/engagement`
3. `GET /api/analytics/reports`
4. `POST /api/analytics/contributions` avec un `eventId` unique.

Exemple local :
```cmd
curl.exe -i -H "X-User-Id: teacher1" -H "X-User-Name: Teacher Demo" -H "X-User-Roles: TEACHER" http://localhost:8085/api/analytics/courses/1/balance
```
Une requête sans identité doit donner 401 ; une identité sans rôle TEACHER/ADMIN doit donner 403.

## 4. Atelier Eureka

Analytics se déclare sous `ANALYTICS-SERVICE` (nom dérivé de `spring.application.name`). Vérifier dans http://localhost:8761 que l'instance est `UP`.

La configuration contient maintenant :
```yaml
eureka:
  client:
    healthcheck:
      enabled: true
```
Actuator permet à Eureka de refléter la santé du service, notamment la disponibilité MongoDB. L'URL locale de vérification est `/actuator/health`.

## 5. Atelier API Gateway

La route est déjà intégrée dans `groupify-gateway/src/main/resources/application.yml` :

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: analytics-service
          uri: lb://analytics-service
          predicates:
            - Path=/api/analytics/**
```

Important : **ne pas ajouter `StripPrefix`**, car le contrôleur Analytics attend le préfixe complet `/api/analytics`.

Tester via Gateway :
```cmd
curl.exe -i -H "X-User-Id: teacher1" -H "X-User-Name: Teacher Demo" -H "X-User-Roles: TEACHER" http://localhost:8090/api/analytics/courses/1/balance
```
Ce test en en-têtes fonctionne uniquement si la Gateway laisse passer ces en-têtes et si Analytics tourne avec le profil `local`. En mode Keycloak, utiliser `Authorization: Bearer <JWT>`.

### Swagger unifié (partie 4)

Analytics expose déjà son OpenAPI à `/v3/api-docs`. La Gateway intègre déjà la route `/api/analytics/**` et l'agrégation springdoc :
```yaml
springdoc:
  swagger-ui:
    urls:
      - name: Analytics
        url: /api/analytics/v3/api-docs
```
Le portail Swagger de la Gateway liste alors la définition Analytics. L'URL exacte de l'interface dépend du port et du chemin springdoc configurés dans la Gateway (dans Groupify, Gateway écoute sur 8090). Le polycopié montre un portail multi-microservices ; ici, l'archive ne fournit que le contrat Analytics.

## 6. Atelier Keycloak

Créer / utiliser le realm `groupify`. Configurer le client front (Authorization Code + PKCE recommandé) et créer les rôles de realm :
- `TEACHER`
- `ADMIN`

Créer deux utilisateurs de test et attribuer les rôles correspondants. Les noms de rôles sont importants : les méthodes `@PreAuthorize` attendent `TEACHER` ou `ADMIN` (pas `user` / `admin` des exemples génériques des ateliers).

Analytics est configuré comme **OAuth2 Resource Server**. Hors profil `local`, il valide signature, expiration et issuer du JWT grâce à :
```text
KEYCLOAK_ISSUER_URI=http://localhost:8180/realms/groupify
```
Le JWT doit contenir les rôles dans `realm_access.roles`. Les appels protégés doivent contenir `Authorization: Bearer <JWT>`. Le filtre `X-User-*` n'est activé que sous le profil `local`.

Dans cette livraison, le mode local est utilisé pour les tests via les en-têtes `X-User-*`. Pour le mode Keycloak en production, la Gateway doit également être configurée comme Resource Server selon le type WebFlux utilisé. Si c'est Spring Cloud Gateway WebFlux, utiliser les starters Security et OAuth2 Resource Server compatibles avec la version Spring Boot du Gateway, `@EnableWebFluxSecurity`, `oauth2ResourceServer().jwt()` et le même issuer URI. Ne pas copier aveuglément les versions Spring Boot 4 / dépendances du polycopié : ce service Analytics est en Spring Boot 3.3.5.

### Load balancing Random (partie 3 du polycopié)

L'atelier demande de tester Random uniquement sur Candidat. Pour Groupify, l'équivalent est `analytics-service`, mais Random ne devient observable que si Eureka contient **au moins deux instances Analytics**. Ajouter côté Gateway, dans un package de configuration non scanné par la Gateway principale :

```java
@Configuration
public class AnalyticsRandomLoadBalancerConfig {
    @Bean
    ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(
            Environment environment,
            LoadBalancerClientFactory factory) {
        String serviceId = environment.getProperty(
                LoadBalancerClientFactory.PROPERTY_NAME);
        return new RandomLoadBalancer(
                factory.getLazyProvider(serviceId, ServiceInstanceListSupplier.class),
                serviceId);
    }
}
```

Puis associer cette configuration à la Gateway :
```java
@LoadBalancerClient(
    name = "analytics-service",
    configuration = AnalyticsRandomLoadBalancerConfig.class
)
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication { ... }
```
Activer les logs `org.springframework.cloud.gateway=DEBUG` et `reactor.netty.http.client=DEBUG`. L'algorithme par défaut doit être identifié **en observant les logs**, pas affirmé sans test. Pour comparer Random, démarrer au moins deux instances Analytics sur des ports distincts, les enregistrer sous le même `spring.application.name=analytics-service`, puis envoyer plusieurs requêtes via Gateway. Sans deux instances, le résultat sera toujours la même instance et ne prouvera pas la stratégie.

## 7. Atelier RabbitMQ : Analytics comme consommateur d'événements

Analytics ne publie pas une candidature ou un job : son rôle Groupify est de **consommer les événements métier** et de mettre à jour ses snapshots analytiques.

| Routing key | Queue Analytics | Effet |
|---|---|---|
| `profile.updated` | `analytics.profile` | actualise le snapshot étudiant |
| `group.formed` | `analytics.group` | actualise le snapshot de groupe |
| `contribution.recorded` | `analytics.contribution` | enregistre une contribution |
| `deliverable.submitted` | `analytics.contribution` | enregistre un livrable |
| `badge.awarded` | `analytics.badge` | enregistre le badge |

Configuration : exchange topic durable `groupify.events`, files durables et DLQ `analytics.dead`. Les tentatives de traitement sont limitées à 3 ; les messages rejetés sont routés vers la DLQ. Les contributions et badges utilisent `eventId` pour éviter les doublons.

Pour activer la consommation, démarrer avec `ANALYTICS_MESSAGING_ENABLED=true`. Les contrats JSON sont documentés dans `src/main/java/com/groupify/analytics/messaging/Events.java` et doivent être partagés avec les équipes productrices.

Exemple de message à publier dans l'interface RabbitMQ, exchange `groupify.events`, routing key `profile.updated` :
```json
{
  "studentId": "student1",
  "displayName": "Student One",
  "gpa": 14.5,
  "skills": {"JAVA": 4, "PYTHON": 3},
  "clusterId": 1,
  "classId": "4DAS10",
  "promotion": "2026-2027"
}
```
Exemple `group.formed` :
```json
{
  "groupId": 101,
  "courseId": 1,
  "courseCode": "AWD",
  "projectId": 1,
  "name": "Groupe 101",
  "memberIds": ["student1", "student2"],
  "status": "PUBLISHED"
}
```
La console RabbitMQ permet de publier des messages de test ; vérifier ensuite les queues `analytics.profile` / `analytics.group` et les données / rapports côté Analytics.

## 8. Atelier Actuator / Observabilité

Les endpoints exposés par cette version sont :
- `/actuator/health` : santé globale + composants (MongoDB, RabbitMQ si activé, readiness Analytics).
- `/actuator/info` : nom, version et description.
- `/actuator/metrics` : liste des métriques Micrometer.
- `/actuator/metrics/http.server.requests` : statistiques HTTP si des requêtes ont été exécutées.
- `/actuator/loggers/com.groupify.analytics` : niveau de log courant.

Exemple pour changer temporairement le niveau de log :
```cmd
curl.exe -i -X POST -H "Content-Type: application/json" -d "{\"configuredLevel\":\"DEBUG\"}" http://localhost:8085/actuator/loggers/com.groupify.analytics
```
Le changement n'est pas persistant après redémarrage. En mode non-local, les endpoints Actuator autres que health/info restent protégés par Spring Security.

Un `AnalyticsReadinessHealthIndicator` personnalisé ping MongoDB. Si MongoDB tombe, `/actuator/health` passe DOWN et Eureka peut retirer l'instance de la sélection des services.

## 9. Communication synchrone / OpenFeign : adaptation correcte

L'atelier OpenFeign construit une relation synchrone entre un microservice consommateur et les services propriétaires des données. Analytics suit une autre stratégie déjà présente dans Groupify : **les services User/Profiling et Course/Group publient des événements RabbitMQ, Analytics maintient des copies locales minimales**. Cette stratégie évite les appels HTTP bloquants lors du calcul des indicateurs et permet à Analytics de fonctionner si un service source est momentanément indisponible.

Il serait incorrect d'ajouter un client Feign factice qui n'est utilisé par aucun cas métier. Le scénario synchrone est donc documenté comme non applicable au flux analytique principal. Si un besoin futur exige une donnée immédiatement à jour, définir d'abord le contrat du service source, puis ajouter un client Feign avec `@EnableFeignClients` et un appel via le nom Eureka.

## 10. Vérifications finales

```cmd
curl.exe -i http://localhost:8085/actuator/health
curl.exe -i http://localhost:8085/actuator/info
curl.exe -i http://localhost:8085/actuator/metrics
curl.exe -i http://localhost:8761/eureka/apps
```

Lancer les tests unitaires depuis le dossier du service :
```cmd
mvn clean test
```

Puis tester via Gateway (port 8090) si elle est disponible. L'archive initiale ne contient ni Gateway ni Keycloak ; leur intégration côté dépôt complet doit être faite aux emplacements indiqués plus haut. Les vérifications d'exécution doivent être faites sur votre PC Windows avec Docker Desktop et Maven/IntelliJ.
