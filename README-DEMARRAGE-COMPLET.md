# Groupify – intégration AWD avec Analytics Service

Ce dossier rassemble le frontend Angular, la Gateway, Eureka et le microservice Analytics.

## Versions et ports

| Composant | Technologie | Port |
|---|---|---:|
| Frontend | Angular 19 | 4200 |
| API Gateway | Spring Boot 3.4.4 / Spring Cloud 2024.0.1 | 8090 |
| Eureka | Spring Boot 3.3.5 / Spring Cloud 2023.0.3 | 8761 |
| Analytics Service | Spring Boot 3.3.5 / Spring Cloud 2023.0.3 | 8085 |
| MongoDB | Mongo 7 | 27018 (hôte) |
| RabbitMQ | RabbitMQ 3 Management | 5672 / 15672 |

## Démarrage rapide (Windows)

Prérequis : Docker Desktop, Java 17, Node.js 20+, npm.

À la racine du dossier :

```powershell
docker compose up -d --build
docker compose ps
```

Attendre que les conteneurs `mongodb-analytics`, `rabbitmq`, `eureka` et `analytics-service` soient démarrés, puis vérifier :

- Eureka : http://localhost:8761
- Gateway health : http://localhost:8090/actuator/health
- Analytics health direct : http://localhost:8085/actuator/health
- Swagger unifié : http://localhost:8090/swagger-ui.html
- OpenAPI Analytics via Gateway : http://localhost:8090/api/analytics/v3/api-docs
- RabbitMQ : http://localhost:15672 (`guest` / `guest`)

Dans un deuxième terminal :

```powershell
cd groupify-front
npm ci
npm start
```

Frontend : http://localhost:4200.

Le frontend est configuré en mode local et `mocks.analytics=false` : les pages Analytics appellent réellement la Gateway. Les autres modules gardent leurs réglages de mock d'origine.

## Tests REST rapides

En mode local, Analytics lit les en-têtes X-User-* (ne pas utiliser ce mode en production).

```powershell
curl.exe -i -H "X-User-Id: teacher1" -H "X-User-Name: Teacher Demo" -H "X-User-Roles: TEACHER" http://localhost:8090/api/analytics/courses/1/balance
curl.exe -i -H "X-User-Id: teacher1" -H "X-User-Name: Teacher Demo" -H "X-User-Roles: TEACHER" http://localhost:8090/api/analytics/courses/1/engagement
curl.exe -i -H "X-User-Id: teacher1" -H "X-User-Name: Teacher Demo" -H "X-User-Roles: TEACHER" http://localhost:8090/api/analytics/reports
```

Résultats de sécurité attendus :
- Sans `X-User-Id` : 401.
- Avec un utilisateur authentifié sans rôle TEACHER/ADMIN : 403.
- Avec TEACHER ou ADMIN : accès autorisé, sous réserve que les données demandées existent.

La base peut être vide au premier démarrage ; le seeder de démonstration du profil local initialise les données si activé. Un 404 métier signifie qu'aucun groupe publié ne correspond à l'identifiant demandé, et non que le routage Gateway est cassé.

## Atelier Eureka et Gateway

- `analytics-service` s'enregistre dans Eureka via `spring.application.name=analytics-service`.
- `groupify-gateway` s'enregistre aussi dans Eureka.
- La route de la Gateway utilise `lb://analytics-service` (pas d'URL/port codé en dur).
- L'algorithme Random est configuré uniquement pour `analytics-service`.
- Pour observer le load balancing, lancer au moins deux instances Analytics enregistrées sous le même nom avec des ports différents. Une seule instance ne permet pas de démontrer la répartition.

## Atelier Actuator

Analytics expose `/actuator/health`, `/actuator/info`, `/actuator/metrics` et `/actuator/loggers`. Le composant `analyticsReadiness` effectue un ping MongoDB. Eureka active son health check client pour refléter la santé applicative.

Exemple de modification temporaire du niveau de log :

```powershell
curl.exe -X POST -H "Content-Type: application/json" -d "{\"configuredLevel\":\"DEBUG\"}" http://localhost:8085/actuator/loggers/com.groupify.analytics
```

## Atelier OpenAPI / Postman

- Swagger direct : http://localhost:8085/swagger-ui/index.html
- Swagger via Gateway : http://localhost:8090/swagger-ui.html
- OpenAPI JSON via Gateway : http://localhost:8090/api/analytics/v3/api-docs

La collection Postman est dans `Analytics-Service.postman_collection.json` (dossier racine). Sélectionner les requêtes via `http://localhost:8090`.

## Keycloak

Le code Analytics possède le profil JWT (hors profil `local`) et valide les jetons du realm `groupify` via `KEYCLOAK_ISSUER_URI`. L'archive frontend contient le mode `keycloak`, mais ne contient pas la configuration/export d'un realm Keycloak prêt à importer. Pour une exécution locale immédiate, garder le mode `local`. Pour la démonstration Keycloak, démarrer un serveur Keycloak, créer le realm `groupify`, le client `angular-frontend` et les rôles realm `TEACHER`, `ADMIN`, puis configurer les mêmes issuer/client dans le frontend et Analytics.

## Communication inter-microservices

Analytics ne fait volontairement pas d'appel OpenFeign synchrone vers les microservices Profiling/Course/Group. Son modèle de données est alimenté par les événements RabbitMQ (snapshots), ce qui découple les calculs analytiques des disponibilités des services sources. L'atelier OpenFeign est donc traité par une justification d'architecture, et non par un appel artificiel ajouté au domaine.

## Limites des tests de livraison

Le code et les configurations ont été adaptés. La compilation Maven et l'exécution Docker ne peuvent pas être certifiées dans cet environnement de travail si Maven/Docker ne sont pas disponibles ; exécuter les commandes ci-dessus sur la machine de développement pour valider l'environnement local.
