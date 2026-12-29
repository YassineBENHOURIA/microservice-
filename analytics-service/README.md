# Analytics Service (microservice 6)

Service de **lecture et d'agrégation** de Groupify : équilibre des groupes, engagement des équipes, synthèse de promotion,
rapports CSV. Il ne gère ni les comptes, ni les groupes, ni les badges : il en garde une **copie locale minimale**
(profils, groupes, badges, contributions) alimentée par événements, ce qui le rend autonome si un autre service tombe.

- Spring Boot 3.3 · Java 17 · MongoDB (`analytics_db`) · RabbitMQ · Eureka client · Config client · Keycloak (JWT)
- Port : **8085** · préfixe : `/api/analytics` · exposé **uniquement via l'API Gateway** (`http://localhost:8090`)

## 1. Lancer (mode démo, sans Keycloak)

```bash
# MongoDB seul suffit (RabbitMQ facultatif)
docker compose -f docker-compose.analytics.yml up -d mongodb-analytics

SPRING_PROFILES_ACTIVE=local EUREKA_ENABLED=false MONGODB_URI=mongodb://localhost:27018/analytics_db \
  mvn spring-boot:run
```

Au premier démarrage (base vide), le profil `local` crée des **données de démonstration** : 24 étudiants
(`student1`..`student24`), 6 groupes pour le module 1 (AWD), 4 pour le module 2 (ML), 4 semaines de contributions,
des badges et des livrables. Le front fonctionne donc immédiatement avec le vrai service.

Variables utiles : `MONGODB_URI`, `EUREKA_ENABLED`, `EUREKA_URL`, `CONFIG_SERVER_URL`, `ANALYTICS_MESSAGING_ENABLED`
(`true` pour consommer RabbitMQ), `RABBITMQ_HOST`, `KEYCLOAK_JWK_URI` (hors profil `local`).

## 2. Liaison avec l'API Gateway

1. **Service -> Eureka** : déjà fait (`spring-cloud-starter-netflix-eureka-client`, nom `analytics-service`).
2. **Gateway -> service** : copier la route de `gateway/analytics-route.yml` dans la config de la Gateway
   (`Path=/api/analytics/**` vers `lb://analytics-service`, sans `StripPrefix`). Sans Eureka : `uri: http://localhost:8085`.
3. **Front -> Gateway** : `src/environments/environment.ts` : `apiUrl: 'http://localhost:8090'` et `mocks.analytics: false`.
4. **Sécurité** : en démo (`auth.mode: 'local'`), le front envoie `X-User-Id/Name/Roles`, la Gateway les laisse passer, le service les lit
   (profil `local`). En mode `keycloak`, le front envoie `Authorization: Bearer <jwt>` ; le service valide le JWT et lit les rôles dans `realm_access.roles`.
5. **Vérifier** : `./scripts/smoke-test.sh http://localhost:8090` (10 requêtes avec le code HTTP attendu) ;
   `./scripts/smoke-test.sh http://localhost:8085` teste le service seul, ce qui isole un problème de Gateway.

## 3. API REST

| Méthode | URI | Rôles | Codes |
|---|---|---|---|
| GET | `/api/analytics/courses/{courseId}/balance` | TEACHER, ADMIN | 200, 401, 403, 404 |
| GET | `/api/analytics/courses/{courseId}/engagement` | TEACHER, ADMIN | 200, 401, 403 |
| GET | `/api/analytics/promotions/{promotionId}/summary` | TEACHER, ADMIN | 200, 401, 403, 404 |
| GET | `/api/analytics/reports` | TEACHER (les siens), ADMIN (tous) | 200, 401, 403 |
| POST | `/api/analytics/reports` `{scope, scopeId, period}` | TEACHER, ADMIN | **202**, 400, 401, 403 |
| GET | `/api/analytics/reports/{id}/download` (CSV) | TEACHER, ADMIN | 200, 401, 403, 404, 409 (pas prêt) |
| POST | `/api/analytics/contributions` | TEACHER, ADMIN | 201, 400, 401, 403, 409 (eventId déjà vu) |

Les trois premières routes et `/reports` reprennent **exactement** les contrats TypeScript du front (`core/models.ts` :
`BalanceReport`, `CourseEngagement`, `PromotionSummary`, `AnalyticsReport`). Erreurs au format `{ "status": 404, "message": "..." }`.

## 4. Événements consommés (RabbitMQ, exchange `groupify.events`, type `topic`)

| Clé de routage | File | Contenu | Effet |
|---|---|---|---|
| `profile.updated` | `analytics.profile` | studentId, displayName, gpa, skills, clusterId, classId, promotion | met à jour `StudentSnapshot` |
| `group.formed` | `analytics.group` | groupId, courseId, courseCode, projectId, name, memberIds, status | met à jour `GroupSnapshot` |
| `contribution.recorded`, `deliverable.submitted` | `analytics.contribution` | eventId, studentId, groupId, courseId, type, weight, metadata (`onTime`), occurredAt | crée un `ContributionEvent` |
| `badge.awarded` | `analytics.badge` | eventId, studentId, groupId, badgeCode, awardedAt | crée un `BadgeAward` |

Idempotence : `eventId` unique (un doublon est ignoré). Erreur de traitement : 3 tentatives puis **Dead Letter Queue** `analytics.dead`.
**Ces contrats sont des propositions** (`messaging/Events.java`) : à valider avec les responsables des services émetteurs.

## 5. Définition des indicateurs

| Indicateur | Définition |
|---|---|
| Écart-type des GPA | écart-type (population) des GPA moyens des groupes ; plus il est bas, plus les groupes sont équilibrés |
| Hasard | même calcul après une répartition aléatoire reproductible (graine 7) des mêmes étudiants |
| Couverture des compétences | % des 5 compétences maîtrisées (niveau >= 4) par au moins un membre, moyenné sur les groupes |
| Diversité | profils (clusters) distincts / min(k, taille du groupe), k = 4 |
| Taux d'actifs | % de membres ayant au moins une contribution dans les 7 derniers jours |
| Livrables à temps | % de groupes avec un livrable soumis dont `metadata.onTime = true` |

## 6. Tests

`BalanceMathTest` (JUnit 5) couvre les calculs d'équilibre : `mvn test`.

## 7. Tester avec Swagger

1. Démarrer le service (profil `local`), puis ouvrir **http://localhost:8085/swagger-ui.html** (JSON OpenAPI : `/v3/api-docs`).
2. Cliquer sur **Authorize** : `X-User-Id` = `teacher1` et `X-User-Roles` = `TEACHER` (ou `ADMIN`), puis **Authorize** et **Close**.
3. Dans un endpoint : **Try it out**, puis **Execute**, et lire le code HTTP et le corps de la réponse.
4. Hors profil `local` (Keycloak) : coller le jeton JWT dans `bearerAuth`.


## Ateliers AWD appliqués à Analytics

Voir `../ATELIERS-AWD-ANALYTICS.md` pour l’adaptation complète des ateliers REST, Eureka, Gateway, Keycloak, RabbitMQ et Actuator. Une collection Postman de tests est fournie dans `../Analytics-Service.postman_collection.json` (adapter `baseUrl` et utiliser les en-têtes de profil local uniquement en développement).
