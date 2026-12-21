# Raport z testów bezpieczeństwa (T-104)

Ten raport obejmuje aplikację Saldo: backend, frontend i konfigurację Nginx. Sprawdzono:
- podatności w zależnościach;
- wynik skanu ZAP;
- kontrolę dostępu do zasobów (IDOR);
- nagłówki bezpieczeństwa;
- limity żądań.

## 1. Zakres i narzędzia

| Narzędzie | Wersja | Do czego |
|---|---|---|
| OWASP Dependency-Check (wtyczka Gradle) | 13.1.0 | skan bibliotek backendu względem NVD (analizator OSS Index wyłączony: wymaga tokena Sonatype Guide) |
| npm audit | npm 11.19.1 | skan bibliotek frontendu |
| OWASP ZAP (obraz `ghcr.io/zaproxy/zaproxy:stable`, `zap-baseline.py`) | 2.17.1 | skan pasywny: lokalny stos produkcyjny (HTTP) i produkcja (HTTPS) |
| JUnit, MockMvc, Testcontainers | z BOM Spring Boot 4.1.2 | testy kontroli dostępu |
| curl | 8.5.0 | sprawdzenie nagłówków, limitów i czasów odpowiedzi |
| Google Chrome, Firefox | aktualne wersje z 2026-12-15 | przejście po aplikacji z CSP |
| Data testów | 2026-12-15 | |

Poza zakresem:
- skan aktywny (ZAP full scan) i testy z logowaniem;
- ręczne testy penetracyjne;
- środowisko staging (T-106).

## 2. Skan zależności

### 2.1 Backend (OWASP Dependency-Check)

Pierwszy skan (2026-12-15, 182 zależności, Spring Boot 4.1.2, springdoc 3.2.0) znalazł w `swagger-ui-5.34.0.jar` 5 CVE biblioteki DOMPurify 3.4.16 (CVE-2026-116804, CVE-2026-116803, CVE-2026-144292, CVE-2026-140391, CVE-2026-116802). W poprawce P-002 zaktualizowano Spring Boot do 4.1.4 i springdoc do 3.2.1 (swagger-ui 5.35.1, DOMPurify 3.4.17). Pełne przejście na Spring Boot 4.2 odrzucono tuż przed zamrożeniem kodu: zmienia wersje Spring Security i Spring Data oraz wycofuje właściwość `server.forward-headers-strategy` używaną w Compose, a nie usuwa podatności w kodzie produkcyjnym.

Skan powtórzono 2026-12-21 (19:24) na 193 zależnościach, z bazą NVD pobraną z kluczem API. Trzy CVE zniknęły (CVE-2026-116804, CVE-2026-116803, CVE-2026-116802). Zostały 2 CVE w tych samych 2 plikach JS `swagger-ui-5.35.1.jar` (`swagger-ui-bundle.js` i `swagger-ui-es-bundle.js`), razem 4 wpisy w raporcie. Oceny pochodzą z RetireJS, bo NVD nie podaje dla nich wyniku CVSS.

| Biblioteka | CVE | CVSS | Dotyczy nas? | Decyzja |
|---|---|---|---|---|
| DOMPurify 3.4.17 (swagger-ui 5.35.1) | CVE-2026-144292 | brak (RetireJS: high) | nie w produkcji: XSS tylko na stronie Swagger UI, która nie jest dostępna przez Nginx (do backendu idzie tylko `/api/`, port 8080 nieopublikowany) | akceptacja; usunięcie wymaga nowszego swagger-ui (kierunek rozwoju, sekcja 8) |
| DOMPurify 3.4.17 (swagger-ui 5.35.1) | CVE-2026-140391 | brak (RetireJS: medium) | jak wyżej | jak wyżej |

W bibliotekach Javy backendu nie znaleziono znanych podatności.

### 2.2 Frontend (npm audit)

| Pakiet | Poziom | Zależność produkcyjna? | Dotyczy nas? | Decyzja |
|---|---|---|---|---|
| cross-spawn 7.0.6–7.1.0 | critical | nie (narzędzia deweloperskie, np. ESLint) | nie: trzy luki dotyczą tylko uruchamiania plików wsadowych w systemie Windows; narzędzia działają na Linuksie, a pakiet nie trafia do obrazu (etap `runner` kopiuje tylko wynik `standalone`) | akceptacja |
| minimatch 7.0.0–11.0.7 (przez `typescript-eslint` i 5 pakietów `@typescript-eslint/*`) | moderate | nie (ESLint) | nie: odmowa usługi przy dopasowaniu wzorców plików w czasie sprawdzania kodu, nie w działającej aplikacji | akceptacja |

Wyniki:
- `npm audit --omit=dev`: found 0 vulnerabilities.
- pełny `npm audit`: 8 pozycji (1 critical, 7 moderate), wszystkie w narzędziach deweloperskich.

Nie użyto `npm audit fix`: zmieniłby tylko narzędzia deweloperskie, a to wykracza poza zakres T-104.

## 3. Skan ZAP baseline

| Środowisko | Cel | Zakres | Wynik |
|---|---|---|---|
| Lokalny stos produkcyjny po zmianach | http://localhost:8081 | skan pasywny | FAIL 0, WARN 7, PASS 61 |
| Produkcja przed zmianami | https://saldo-app.pl | skan pasywny | FAIL 0, WARN 11, PASS 57 |
| Produkcja po wdrożeniu zmian | https://saldo-app.pl | skan pasywny | FAIL 0, WARN 8 |

Produkcję skanowano wyłącznie pasywnie: bez ataków, bez logowania i bez zakładania kont. Skan ZAP na stagingu (`test.saldo-app.pl`) nie był wykonywany: strony stagingu są pod hasłem Basic, a produkcja ma skan z T-104 (te same obrazy i konfiguracja Nginx); skan stagingu jest kierunkiem rozwoju.

Opcja `-config spider.processform=false` nie wyłączyła przetwarzania formularzy. Pająk wysłał formularze metodą GET do stron frontendu (np. `/register?email=zaproxy%40example.com&…`). Formularze bez JavaScriptu nie wywołują jednak API, więc skan pozostał bezpieczny. Potwierdzają to dzienniki Nginx: lokalnie 0 żądań POST w czasie skanu, a na serwerze 0 żądań `POST /api/v1/auth/register`.

### 3.1 Ustalenia i decyzje

| Alert (ID reguły) | Ryzyko | Środowisko | Opis | Decyzja |
|---|---|---|---|---|
| Content Security Policy (CSP) Header Not Set (10038) | Medium | produkcja przed | brak CSP | naprawione: `Content-Security-Policy` w `location /` (`nginx/snippets/app.conf`) |
| Missing Anti-clickjacking Header (10020) | Medium | produkcja przed | brak `X-Frame-Options` na stronach frontendu | naprawione: `X-Frame-Options: DENY` i `frame-ancestors 'none'` |
| X-Content-Type-Options Header Missing (10021) | Low | produkcja przed | brak `nosniff` na stronach i plikach frontendu | naprawione: `X-Content-Type-Options: nosniff` w Nginx |
| Server Leaks Information via "X-Powered-By" (10037) | Low | produkcja przed | `X-Powered-By: Next.js` | naprawione: `proxy_hide_header X-Powered-By` |
| CSP: script-src unsafe-inline (10055) | Medium | lokalnie po zmianach | `'unsafe-inline'` w `script-src` | uzasadnione: Next.js wstawia skrypty inline; usunięcie wymaga nonce i `'strict-dynamic'` oraz dynamicznego renderowania wszystkich stron (kierunek rozwoju) |
| CSP: style-src unsafe-inline (10055) | Medium | lokalnie po zmianach | `'unsafe-inline'` w `style-src` | uzasadnione: style inline Next.js i atrybuty `style` wykresów; jak wyżej |
| Cross-Origin-Embedder/Opener/Resource-Policy Header Missing (90004) | Low | oba | brak nagłówków izolacji między źródłami | uzasadnione: poza zakresem zadania; aplikacja nie osadza cudzych zasobów i nie jest osadzana (`frame-ancestors 'none'`); kierunek rozwoju |
| Permissions Policy Header Not Set (10063) | Low | oba | brak `Permissions-Policy` | uzasadnione: aplikacja nie używa kamery, mikrofonu ani lokalizacji; kierunek rozwoju |
| Information Disclosure - Sensitive Information in URL (10024) | Informational | oba | formularze logowania, rejestracji i „nie pamiętam hasła” nie mają `method="post"`; bez JavaScriptu (pająk, strona przed hydratacją) przeglądarka wysyła pola w adresie, np. `/login?email=…&password=…` | znalezisko o niskim ryzyku: Nginx zapisuje tylko ścieżkę bez zapytania (sekcja 7), ale adres trafia do historii przeglądarki; naprawione w P-002: `method="post"` w formularzach logowania, rejestracji, „nie pamiętam hasła” i resetu hasła (po ponownym skanie alert powinien zniknąć) |
| Authentication Request Identified (10111) | Informational | oba | ZAP rozpoznał formularz logowania | informacja |
| Content-Type Header Missing (10019) | Informational | oba | odpowiedzi 307 (`/`, `/robots.txt`, `/sitemap.xml`) bez treści | uzasadnione: przekierowanie bez treści nie potrzebuje `Content-Type` |
| Re-examine Cache-control Directives (10015) | Informational | produkcja przed | `s-maxage=31536000` na `/forgot-password` i `/register` | uzasadnione: statyczne, publiczne strony bez danych użytkownika, wygenerowane przy budowaniu |
| Non-Storable / Storable and Cacheable / Storable but Non-Cacheable Content (10049) | Informational | oba | nagłówki cache | uzasadnione: strony z danymi mają `no-store`, pliki `/_next/static` z hashem w nazwie mają `max-age=31536000` (zamierzone) |
| — | — | produkcja po | po wdrożeniu zniknęły alerty 10038 (brak CSP), 10020 (brak `X-Frame-Options`), 10021 (brak `X-Content-Type-Options`) i 10037 (`X-Powered-By`); pojawił się 10055 (`'unsafe-inline'` w nowym CSP); pozostałe alerty jak przed zmianami | zgodne z oczekiwaniem; decyzje jak w wierszach wyżej |

## 4. Kontrola dostępu do zasobów (IDOR)

Cudzy zasób zwraca 404 zamiast 403, żeby nie zdradzać, że istnieje. Brak tokena zwraca 401 na każdym chronionym endpoincie.

| Zasób i endpoint | Test |
|---|---|
| `GET /transactions/{id}` | `TransactionIntegrationTest.Ownership.shouldReturn404WhenReadingTransactionOfAnotherUser` |
| `PUT /transactions/{id}` | `TransactionIntegrationTest.Ownership.shouldReturn404AndKeepDataWhenUpdatingTransactionOfAnotherUser` |
| `PUT /transactions/{id}` (własna transakcja, cudza kategoria) | `AccessControlIntegrationTest.shouldReturn404AndKeepCategoryWhenOwnTransactionIsMovedToAnotherUsersCategory` |
| `DELETE /transactions/{id}` | `TransactionIntegrationTest.Ownership.shouldReturn404AndKeepRowWhenDeletingTransactionOfAnotherUser` |
| `GET /transactions` | `TransactionIntegrationTest.Ownership.shouldNotListTransactionsOfAnotherUser` |
| `POST /transactions` (cudza kategoria) | `TransactionIntegrationTest.CreateTransaction.shouldReturn404ForCategoryOwnedByAnotherUser` |
| `POST /transactions/import` (cudza kategoria) | `TransactionImportIntegrationTest.shouldNotUseCategoryOfAnotherUser` |
| `GET /categories` | `AccessControlIntegrationTest.shouldListOwnCustomCategoryButNeverAnotherUsersCategory` |
| `POST /categories` | brak identyfikatora zasobu w żądaniu; kategoria powstaje dla właściciela tokena (`userId` tylko z tokena) |
| `POST /budget-limits` (cudza kategoria) | `AccessControlIntegrationTest.shouldReturn404AndSaveNothingWhenLimitCategoryBelongsToAnotherUser` |
| `GET /budget-limits/usage` | `GetBudgetUsageIntegrationTest.shouldNotCountOtherUsersSpendingInTheSameSystemCategory` |
| `GET /savings-goals` | `SavingsGoalsIntegrationTest.shouldListOnlyOwnGoalsSortedByTargetDateThenId` |
| `PUT` i `DELETE /savings-goals/{id}` | `SavingsGoalsIntegrationTest.shouldReturn404AndKeepForeignGoalOnUpdateAndDelete` |
| `POST /savings-goals/{id}/deposit` | `DepositToGoalIntegrationTest.shouldReturn404AndLeaveForeignGoalUntouched` |
| `GET /recurring-payments` | `RecurringPaymentsIntegrationTest.shouldListOnlyOwnPaymentsSortedByNextDueDateThenId` |
| `POST /recurring-payments` (cudza kategoria) | `RecurringPaymentsIntegrationTest.shouldReturn404AndSaveNothingWhenCategoryBelongsToAnotherUser` |
| 31 chronionych endpointów bez tokena | `AccessControlIntegrationTest.shouldReturn401WithoutToken` |

Wynik: `./gradlew test` zakończył się BUILD SUCCESSFUL. W klasie `AccessControlIntegrationTest` przeszły 34 testy (31 adresów i 3 testy własności), bez błędów.

## 5. Nagłówki bezpieczeństwa (Nginx)

| Nagłówek | Wartość | Gdzie ustawiony |
|---|---|---|
| Strict-Transport-Security | `max-age=31536000` (bez `includeSubDomains`: nie każda przyszła subdomena, np. `test.` z T-106, musi od początku działać po HTTPS; decyzja z T-093) | `nginx.https.conf` (tylko HTTPS) |
| X-Content-Type-Options | `nosniff` | `nginx/snippets/app.conf` |
| X-Frame-Options | `DENY` | `nginx/snippets/app.conf` |
| Content-Security-Policy (tylko odpowiedzi frontendu) | `default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'` | `nginx/snippets/app.conf` |
| Referrer-Policy: no-referrer (tylko `/reset-password`) | z Next.js (`next.config.ts`) | frontend |

Kopie nagłówków wysyłane przez Spring Security i Next.js są ukryte (`proxy_hide_header`), więc każdy nagłówek występuje jeden raz. Sprawdzono to także przy odpowiedzi 401 z backendu. `X-Powered-By` nie jest wysyłany.

Wdrożenie CSP przebiegało w trzech krokach:
1. Najpierw włączono `Content-Security-Policy-Report-Only`.
2. Z otwartą konsolą przeglądarki przeszło się po aplikacji: logowanie, dashboard z wykresami, dodanie transakcji z podpowiedzią AI, eksport CSV i PDF, import CSV, budżety, cele, płatności cykliczne, analityka, ustawienia, ciemny motyw. Przy każdej stronie odświeżano ją (F5).
3. Po tym przejściu przełączono nagłówek na `Content-Security-Policy`.

Przejście wykonano w Google Chrome i wykazało 0 naruszeń przy pierwszym przejściu, więc dyrektywy zostały bez zmian. Firefox nie raportuje naruszeń polityki Report-Only bez `report-uri`, dlatego do tego przejścia użyto Chrome. Po włączeniu CSP aplikacja działała bez blokad w Chrome i w Firefoksie.

Stan produkcji przed zmianami (`curl -sI https://saldo-app.pl/login`): był `strict-transport-security`, był `x-powered-by: Next.js`, a brakowało `content-security-policy`, `x-frame-options` i `x-content-type-options`. Stan po wdrożeniu zmian (2026-12-15): `/login` ma po jednym `strict-transport-security: max-age=31536000`, `content-security-policy: default-src 'self'; …`, `x-content-type-options: nosniff` i `x-frame-options: DENY`, bez `x-powered-by`. `/api/v1/health` ma te same nagłówki bez CSP.

Ograniczenie: `'unsafe-inline'` w `script-src` i `style-src` jest konieczne, bo Next.js wstawia skrypty i style inline. Usunięcie go wymaga nonce i `'strict-dynamic'` oraz dynamicznego renderowania wszystkich stron. To wyłącza statyczne generowanie i zwiększa koszt serwera, więc zostaje jako kierunek rozwoju.

## 6. Limity żądań

| Strefa | Adresy | Limit | Wynik sprawdzenia |
|---|---|---|---|
| `auth_zone` | `/api/v1/auth/login`, `register`, `password-reset/request`, `password-reset/confirm` | 10 żądań/min na adres IP, serie do 10 | 25 błędnych logowań pod rząd: 11 × 401, 14 × 429 |
| `ai_zone` | `/api/v1/ai/` | 60 żądań/min na adres IP, serie do 30 | 40 żądań pod rząd (bez tokena, więc bez wywołania Gemini): 31 × 401, 9 × 429 |

Odpowiedź po przekroczeniu limitu ma:
- status `HTTP/1.1 429 Too Many Requests`;
- nagłówek `Content-Type: application/problem+json`;
- nagłówki `X-Content-Type-Options` i `X-Frame-Options`;
- ciało `{"type":"about:blank","title":"Zbyt wiele żądań","status":429,"detail":"Zbyt wiele prób. Spróbuj ponownie za chwilę."}`, w którym polskie litery są zapisane jako `\u…` w JSON.

Frontend pokazuje ten komunikat pod formularzem logowania bez żadnych zmian w kodzie. Zwykłe użycie (kilka logowań, podpowiedzi AI przy wpisywaniu opisu) nie przekracza limitów.

Na produkcji 13 błędnych logowań z jednego adresu dało 12 × 401 i 1 × 429. Jedno żądanie więcej przeszło, bo przez internet pętla trwa dłużej i licznik zdążył się odnowić o jedną próbę. Limit liczy się osobno dla adresu klienta, a nie dla adresu sieci Dockera.

Ograniczenie: limit liczy się na adres IP, a nie na konto. Wiele kont za jednym adresem (np. sieć biura) dzieli jeden limit. Limit na adres e-mail w backendzie to kierunek rozwoju.

## 7. Ustalenia z innych zadań i wdrożenia

| Obszar | Ustalenie | Decyzja |
|---|---|---|
| Czas odpowiedzi resetu hasła | konto istniejące: średnio 5,2 ms (20 pomiarów, od 2,5 do 9,7 ms); konto nieistniejące: średnio 4,6 ms (10 pomiarów, od 2,7 do 5,5 ms); zawsze 202 | brak mierzalnej różnicy: zakresy się pokrywają, a różnica średnich (0,6 ms) jest mniejsza niż rozrzut pojedynczych pomiarów |
| Dziennik dostępu Nginx | po otwarciu `/reset-password?token=TESTOWY_TOKEN` dziennik zawiera tylko `GET /reset-password HTTP/1.1` (bez `?token=`) | zgodne z założeniem (`log_format saldo` z `$uri`) |
| Nagłówki strony resetu hasła | `Referrer-Policy: no-referrer`, `Content-Security-Policy`, `X-Frame-Options`, `X-Content-Type-Options`, każdy jeden raz | zgodne z założeniem |
| Dziennik błędów Nginx | `error_log` przy 502/504 zapisuje pełną linię żądania z `?token=` (token jednorazowy, ważny 30 minut) | ryzyko przyjęte |
| Zgadywanie tokenu resetu | token ma 256 bitów; `POST /auth/password-reset/confirm` jest w `auth_zone` (10 prób/min na adres IP, serie do 10) | ryzyko pomijalne |
| HSTS | bez `includeSubDomains` | świadomie; włączyć dopiero, gdy wszystkie subdomeny mają HTTPS |
| SSH | `sshd -T`: `passwordauthentication no`, `pubkeyauthentication yes`, `permitrootlogin no` | logowanie tylko kluczem, bez konta root (zgodne z T-093) |
| Zapora `ufw` i Docker | porty opublikowane przez Docker omijają `ufw`; opublikowane są tylko porty Nginx (`0.0.0.0:80`, `[::]:80`, `0.0.0.0:443`, `[::]:443`), a baza (5432), backend (8080) i frontend (3000) są dostępne tylko w sieci Dockera; reguły `ufw`: aktywna, domyślnie `deny (incoming)`, `deny (routed)`, wpuszczane tylko 22/tcp, 80/tcp, 443/tcp (IPv4 i IPv6) | zgodne z założeniem; Docker publikuje tylko porty, które `ufw` i tak wpuszcza |
| IPv6 | `saldo-app.pl` i `www.saldo-app.pl` nie mają rekordu AAAA (`resolvectl`, 2026-12-15); `test.saldo-app.pl` też go nie ma (`resolvectl`, 2026-12-21) | rekord AAAA dodać dopiero po włączeniu IPv6 w Dockerze (inaczej wszyscy klienci IPv6 dzielą jeden limit żądań) |
| Swagger | `/swagger-ui.html` i `/v3/api-docs` nie są dostępne przez Nginx (kierowane do frontendu) | zgodne z założeniem; podstawa akceptacji podatności DOMPurify (sekcja 2.1) |

## 8. Ograniczenia i kierunki rozwoju

- **CSP z `'unsafe-inline'`:** docelowo nonce i `'strict-dynamic'` (koszt: dynamiczne renderowanie).
- **Brakujące nagłówki:** `Permissions-Policy` i nagłówki `Cross-Origin-*`.
- **Limit żądań na adres IP:** docelowo także na adres e-mail (backend).
- **Tokeny JWT:** reset hasła i zmiana hasła nie unieważniają wydanych tokenów (ważnych do 24 h). Docelowo para access i refresh token albo unieważnianie znacznikiem czasu.
- **Spring Boot 4.2 i springdoc 3.3.x (swagger-ui ≥ 5.36):** usunąć 2 pozostałe CVE DOMPurify 3.4.17 ze Swagger UI (sekcja 2.1); wcześniej zamienić w Compose `SERVER_FORWARD_HEADERS_STRATEGY` na `server.request.header.forwarded.strategy`.
- **Skan aktywny i testy z logowaniem:** ZAP full scan oraz skan baseline stagingu (strony pod hasłem Basic: skan z nagłówkiem `Authorization`).
- **Skan zależności w CI:** cykliczny, z kluczem NVD w sekretach GitHub.
