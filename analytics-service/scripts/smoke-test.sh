#!/usr/bin/env bash
# Test de bout en bout : front -> API Gateway -> Analytics Service (profil "local", données de démo).
# Usage : ./scripts/smoke-test.sh [http://localhost:8090]   (adresse de la Gateway ; 8085 pour tester le service seul)
BASE="${1:-http://localhost:8090}"
T=(-H "X-User-Id: teacher1" -H "X-User-Name: Amel Haddad" -H "X-User-Roles: TEACHER")
A=(-H "X-User-Id: admin1" -H "X-User-Name: Admin" -H "X-User-Roles: ADMIN")
S=(-H "X-User-Id: student1" -H "X-User-Name: Sara" -H "X-User-Roles: STUDENT")
show() { echo; echo "== $1"; shift; curl -s -o /tmp/out.json -w "HTTP %{http_code}\n" "$@"; head -c 400 /tmp/out.json; echo; }

show "1. équilibre du module 1 (enseignant)  -> 200"   "${T[@]}" "$BASE/api/analytics/courses/1/balance"
show "2. engagement du module 1 (enseignant) -> 200"   "${T[@]}" "$BASE/api/analytics/courses/1/engagement"
show "3. résumé promotion 4DAS (admin)       -> 200"   "${A[@]}" "$BASE/api/analytics/promotions/4DAS/summary"
show "4. module sans groupe                  -> 404"   "${T[@]}" "$BASE/api/analytics/courses/99/balance"
show "5. étudiant sur une route enseignant   -> 403"   "${S[@]}" "$BASE/api/analytics/courses/1/balance"
show "6. sans identité                       -> 401"   "$BASE/api/analytics/courses/1/balance"
show "7. demande de rapport                  -> 202"   "${A[@]}" -H "Content-Type: application/json" -X POST \
     -d '{"scope":"COURSE","scopeId":"AWD","period":"Semaine 5"}' "$BASE/api/analytics/reports"
sleep 2
show "8. liste des rapports (READY attendu)  -> 200"   "${A[@]}" "$BASE/api/analytics/reports"
show "9. contribution (puis doublon)         -> 201"   "${T[@]}" -H "Content-Type: application/json" -X POST \
     -d '{"eventId":"smoke-1","studentId":"student1","groupId":1,"courseId":1,"type":"COMMIT"}' "$BASE/api/analytics/contributions"
show "10. même eventId                       -> 409"   "${T[@]}" -H "Content-Type: application/json" -X POST \
     -d '{"eventId":"smoke-1","studentId":"student1","groupId":1,"courseId":1,"type":"COMMIT"}' "$BASE/api/analytics/contributions"
