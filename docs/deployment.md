# Wdrożenie: środowisko testowe i produkcja (T-106)

Dokument opisuje, jak nowa wersja aplikacji trafia na serwer VPS: najpierw na środowisko testowe (staging), po testach na produkcję. Na serwerze działa użytkownik `ubuntu` (`ssh ubuntu@saldo-app.pl`); pliki trafiają na serwer wyłącznie przez Git (`git pull`), bez `rsync`.

## 1. Układ na serwerze

| | Produkcja | Staging |
|---|---|---|
| Adres | `https://saldo-app.pl` | `https://test.saldo-app.pl` (strony pod hasłem, `/api/` bez hasła) |
| Katalog | `~/praca-inzynierska` | `~/saldo-staging` |
| Plik Compose | `docker-compose.prod.yml` | `docker-compose.staging.yml` |
| Projekt Compose | `saldo-prod` | `saldo-staging` |
| Wolumen bazy | `saldo-prod_postgres_data` | `saldo-staging_postgres_data` |
| Plik `.env` | `~/praca-inzynierska/.env` | `~/saldo-staging/.env` (własna baza, hasło bazy i `JWT_SECRET`) |
| Działanie | stale | ręcznie, tylko w czasie testów i wdrożeń |

- Porty 80 i 443 zajmuje wyłącznie Nginx produkcji i on obsługuje oba adresy (`nginx/snippets/staging.conf`). Staging nie ma Nginx ani opublikowanych portów (porty Dockera omijają `ufw`).
- Wspólna jest tylko sieć Dockera `saldo-staging-edge`, przez którą Nginx produkcji dociera do kontenerów `staging-backend` i `staging-frontend`. Gdy staging jest zatrzymany, Nginx działa normalnie, a `test.saldo-app.pl` zwraca 502.
- Staging nie używa Gemini (podpowiedzi kategorii działają tylko na słowach kluczowych) i nie wysyła e-maili.
- Limity żądań (`auth_zone`, `ai_zone`) są wspólne dla obu adresów: liczą się na adres klienta, niezależnie od hosta.
- DNS: rekord A bez rekordu AAAA (inaczej wszyscy klienci IPv6 dzielą jeden licznik limitu).

## 2. Jednorazowa konfiguracja stagingu

1. DNS: rekord A `test` na ten sam adres IP co `saldo-app.pl`; bez AAAA. Sprawdzenie: `resolvectl query test.saldo-app.pl` pokazuje tylko adres IPv4.
2. Certyfikat (osobny, nie rusza certyfikatu produkcji), na serwerze w `~/praca-inzynierska`:
```bash
docker compose -f docker-compose.prod.yml run --rm --entrypoint certbot certbot certonly --webroot -w /var/www/certbot -d test.saldo-app.pl --dry-run
docker compose -f docker-compose.prod.yml run --rm --entrypoint certbot certbot certonly --webroot -w /var/www/certbot -d test.saldo-app.pl
```
Odnawia go istniejący kontener `certbot` (co 12 h sprawdza wszystkie certyfikaty).
3. Hasło do stron stagingu (plik poza Gitem, `~/praca-inzynierska`):
```bash
printf 'saldo-test:%s\n' "$(openssl passwd -apr1)" > nginx/snippets/staging.htpasswd
```
4. Katalog stagingu i jego `.env` z własnymi sekretami:
```bash
git clone https://github.com/Jakub137/praca-inzynierska.git ~/saldo-staging
cd ~/saldo-staging
cp .env.staging.example .env && chmod 600 .env
sed -i "s|^POSTGRES_PASSWORD=.*|POSTGRES_PASSWORD=$(openssl rand -hex 24)|" .env
sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')|" .env
```
5. Nginx produkcji: sekcja 5.

## 3. Wdrożenie nowej wersji: staging, potem produkcja

### 3.1 Staging

1. Gałąź jest wypchnięta na GitHub (`git push`). Na serwerze:
```bash
cd ~/saldo-staging
git fetch origin
git switch --detach origin/<gałąź>
free -h
```
Na serwerze 4 GB przed budowaniem powinno być co najmniej 1,5 GB pamięci dostępnej (`available`).
2. Zbuduj obrazy po kolei i uruchom stos:
```bash
docker compose -f docker-compose.staging.yml build staging-backend
docker compose -f docker-compose.staging.yml build staging-frontend
docker compose -f docker-compose.staging.yml up -d --wait
```
Migracje Flyway wykonują się przy starcie backendu na bazie stagingu: `docker compose -f docker-compose.staging.yml logs --tail 100 staging-backend`.
3. Testy w przeglądarce na `https://test.saldo-app.pl` (okno na hasło, potem normalne logowanie do aplikacji), w razie potrzeby k6 i Lighthouse (`docs/performance-report.md`, sekcja 11).
4. Po testach zatrzymaj staging (dane zostają w wolumenie):
```bash
docker compose -f docker-compose.staging.yml stop
```

### 3.2 Produkcja

1. Zmerguj Pull Request (zielone CI).
2. Zrzut bazy produkcji przed wdrożeniem (kopia OVH go nie zastępuje):
```bash
mkdir -p ~/backup
cd ~/praca-inzynierska
git rev-parse HEAD > ~/backup/prod-before-deploy.sha
docker compose -f docker-compose.prod.yml exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" "$POSTGRES_DB"' > ~/backup/saldo-prod-$(date +%F-%H%M).sql
```
3. Pobierz `main` i przebuduj zmienione usługi:
```bash
git switch main
git pull origin main
docker compose -f docker-compose.prod.yml up -d --build
```
Gdy zmienił się `nginx/nginx.https.conf` (plik montowany pojedynczo, po `git pull` kontener widzi starą wersję), odtwórz Nginx: `docker compose -f docker-compose.prod.yml up -d --force-recreate --no-deps nginx`. Gdy zmieniły się tylko pliki z `nginx/snippets/` (katalog montowany): `docker compose -f docker-compose.prod.yml exec nginx nginx -t`, a po sukcesie `docker compose -f docker-compose.prod.yml exec nginx nginx -s reload`.
4. Sprawdź produkcję (sekcja 4, punkt 4).
5. Cofnięcie kodu: `git switch --detach $(cat ~/backup/prod-before-deploy.sha)` i `docker compose -f docker-compose.prod.yml up -d --build`. Migracje Flyway nie cofają się same: po wdrożeniu z migracją pozostaje powrót do zrzutu z punktu 2.

## 4. Zmiana w Nginx produkcji i cofnięcie

1. Zapisz stan wyjściowy:
```bash
cd ~/praca-inzynierska
mkdir -p ~/backup
git branch --show-current > ~/backup/prod-before-nginx.branch
git rev-parse HEAD > ~/backup/prod-before-nginx.sha
```
2. Pobierz zmianę (`git switch` albo `git pull`) i sprawdź nową konfigurację w jednorazowym kontenerze (nie dotyka działającego Nginx):
```bash
docker compose -f docker-compose.prod.yml run --rm --no-deps nginx nginx -t
```
Oczekiwane: `test is successful`. Przy błędzie nie idź dalej.
3. Odtwórz Nginx (kilka sekund przerwy):
```bash
docker compose -f docker-compose.prod.yml up -d --force-recreate --no-deps nginx
sleep 15
docker compose -f docker-compose.prod.yml ps
```
4. Sprawdź produkcję (z laptopa): `http://saldo-app.pl/` i `https://www.saldo-app.pl/` dają 301 na `https://saldo-app.pl/`, `https://saldo-app.pl/login` i `https://saldo-app.pl/api/v1/health` dają 200:
```bash
curl -sS -o /dev/null -w 'http  -> %{http_code} %{redirect_url}\n' http://saldo-app.pl/
curl -sS -o /dev/null -w 'www   -> %{http_code} %{redirect_url}\n' https://www.saldo-app.pl/
curl -sS -o /dev/null -w 'login -> %{http_code}\n' https://saldo-app.pl/login
curl -sS -o /dev/null -w 'api   -> %{http_code}\n' https://saldo-app.pl/api/v1/health
```
5. Cofnięcie (gdy cokolwiek z punktów 2–4 zawodzi):
```bash
cd ~/praca-inzynierska
git switch "$(cat ~/backup/prod-before-nginx.branch)"
docker compose -f docker-compose.prod.yml up -d --force-recreate --no-deps nginx
sleep 15
docker compose -f docker-compose.prod.yml ps
```
Potem powtórz sprawdzenie z punktu 4.

## 5. Zatrzymanie, reset danych i czego nie robić

- Zatrzymanie stagingu (dane zostają): `docker compose -f docker-compose.staging.yml stop` w `~/saldo-staging`.
- Reset danych stagingu (czysta baza, ponowny test migracji), tylko w `~/saldo-staging` i tylko z `-f docker-compose.staging.yml`: `docker compose -f docker-compose.staging.yml down -v`.
- Test resetu hasła na stagingu: skopiuj tymczasowo `MAIL_*` z `.env` produkcji do `~/saldo-staging/.env`, odtwórz backend (`docker compose -f docker-compose.staging.yml up -d --force-recreate staging-backend`), po teście przywróć domyślne wartości i odtwórz backend ponownie.
- ⛔ `down -v` w `~/praca-inzynierska` (kasuje bazę produkcji), `git clean -x`, `docker network rm saldo-staging-edge`.
- ⛔ Nie usuwaj certyfikatu `test.saldo-app.pl` (`certbot delete`) bez usunięcia `include …/staging.conf` z `nginx.https.conf`: Nginx produkcji nie wystartuje bez plików certyfikatu.
- ⛔ Nie kopiuj `.env` produkcji do stagingu i nie dodawaj klucza Gemini ani opublikowanych portów do `docker-compose.staging.yml`.
- ⛔ Nie dodawaj rekordu AAAA dla `test.saldo-app.pl`.
