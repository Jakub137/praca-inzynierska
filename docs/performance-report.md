# Raport wydajności i jakości kodu (T-105)

Raport obejmuje aplikację Saldo:
- testy obciążenia REST (k6);
- czas ładowania widoków (Lighthouse);
- import i eksport;
- trafność modułu AI;
- pokrycie testami (JaCoCo, Vitest);
- analizę statyczną (SonarQube);
- krótki test na środowisku testowym (staging, sekcja 11).

Pomiary z sekcji 1–10 wykonano 2026-12-15, a z sekcji 11 2026-12-16.

## 1. Zakres i narzędzia

| Narzędzie | Wersja | Do czego |
|---|---|---|
| k6 | 2.4.0 (obraz Docker `grafana/k6:2.4.0`) | obciążenie REST, import/eksport, pomiar AI |
| Lighthouse (Chromium DevTools, tryb Desktop) | Chromium 158.0.8127.107 | LCP widoków |
| JaCoCo | 0.8.16 | pokrycie backendu |
| Vitest z `@vitest/coverage-v8` | 5.1.2 | pokrycie frontendu |
| SonarQube Community Build | 26.12.0.136340 (tryb MQR) | analiza statyczna backendu i frontendu |
| Docker / Docker Compose (laptop) | 29.1.3 / 2.40.3 | uruchomienie stosu produkcyjnego lokalnie |
| Data pomiarów | 2026-12-15 | |

Poza zakresem:
- testy `POST /ai/*` pod obciążeniem (limit `ai_zone` i koszt Gemini);
- test wytrzymałościowy (soak);
- analiza planów zapytań (`EXPLAIN`).

## 2. Środowisko i dane

- **Laptop:** Intel Core i3-14100F (4 rdzenie, 8 wątków), 16 GB RAM (15,47 GiB widoczne dla Dockera). k6 i cała aplikacja (Nginx, frontend, backend, baza) działały na tym samym laptopie i dzieliły procesor, więc wyniki są ostrożne (gorsze niż przy osobnym generatorze obciążenia).
- **Stos:** `docker-compose.prod.yml`, czyli ten sam co na serwerze. Backend ma limit pamięci 768M i `MaxRAMPercentage=75.0`, a Nginx działa z limitami żądań z T-104.
- **Dane:** jedno konto testowe:
  - 20 000 transakcji rozłożonych na 24 miesiące, wstawionych bezpośrednio do bazy;
  - około 860 transakcji dodanych w czasie testu obciążenia;
  - 2000 z importów CSV;
  - 3 limity budżetowe i 2 cele oszczędnościowe.

  Konto usunięto po pomiarach.
- **Limity Nginx a testy:**
  - skrypt loguje się raz w `setup()` i wszyscy wirtualni użytkownicy korzystają z tego samego tokena;
  - osobny scenariusz `login` wykonuje 6 logowań na minutę, czyli poniżej `auth_zone` (10/min, seria 10);
  - endpointy `/ai/*` nie są obciążane.

## 3. Test obciążenia REST (k6)

Profil:
- 20 użytkowników przegląda aplikację (dashboard, lista transakcji, wykresy);
- 5 użytkowników dodaje transakcje;
- logowanie 6 razy na minutę;
- około 3 minut przy pełnym obciążeniu (całość 3 min 54 s).

Wymaganie: p95 < 200 ms.

| Endpoint | p50 | p95 | Maks. | Wymaganie p95 < 200 ms |
|---|---|---|---|---|
| `GET /dashboard/summary` | 28,1 ms | 46,1 ms | 68,5 ms | spełnione |
| `GET /savings-goals` | 5,0 ms | 7,9 ms | 13,4 ms | spełnione |
| `GET /transactions?page=0&size=5` (ostatnie) | 13,1 ms | 19,1 ms | 28,4 ms | spełnione |
| `GET /budget-limits/usage` | 7,7 ms | 11,4 ms | 19,0 ms | spełnione |
| `GET /transactions` (15 wierszy, filtr 90 dni) | 12,2 ms | 17,5 ms | 53,3 ms | spełnione |
| `GET /analytics/monthly-balance` | 18,1 ms | 26,0 ms | 36,8 ms | spełnione |
| `GET /analytics/category-distribution` | 11,8 ms | 18,2 ms | 33,0 ms | spełnione |
| `POST /transactions` | 47,4 ms | 52,3 ms | 122,0 ms | spełnione |
| `POST /auth/login` | 209,4 ms | 223,3 ms | 231,8 ms | nie (uzasadnione, niżej) |
| **Wszystkie żądania** | 12,3 ms | 49,0 ms | 231,8 ms | spełnione |

Podsumowanie:
- **Przepustowość:** 5722 żądania w 3 min 54 s (24,4 żądania/s).
- **Błędy:** 2 z 5722 (0,03%). Dwa z 865 żądań `POST /transactions` nie zwróciły 201.
- **Backend w szczycie:** procesor do 41,5%, pamięć do 407 MiB z 768 MiB (53%).
- **Baza:** procesor do 32%, pamięć 67 MiB.

Wnioski:
- Wszystkie endpointy danych mieszczą się w wymaganiu z kilkukrotnym zapasem (p95 od 8 do 52 ms).
- Logowanie przekracza próg, bo hasło jest sprawdzane algorytmem BCrypt. Ten algorytm celowo jest wolny (około 200 ms na próbę), żeby utrudnić łamanie haseł. Skrócenie czasu oznaczałoby osłabienie zabezpieczenia, więc wymaganie p95 < 200 ms nie obejmuje logowania.
- Wykonano jeden przebieg pomiarowy (zamiast planowanych trzech). Zapas do wymagania jest wielokrotny, więc powtórzenia nie zmieniłyby wniosku; w raporcie to ograniczenie.

## 4. Widoki aplikacji (Lighthouse, LCP)

Wymaganie: widok ładuje się w < 2 s. Pomiar w trybie Desktop: 3 przebiegi na każdy widok, w tabeli mediana LCP (Largest Contentful Paint, czyli moment pojawienia się głównej treści).

| Widok | Lokalnie (konto z ~23 000 transakcji) | https://saldo-app.pl (konto bez transakcji) | Wymaganie < 2 s |
|---|---|---|---|
| /dashboard | 0,3 s | 0,4 s | spełnione |
| /transactions | 0,2 s | 0,4 s | spełnione |
| /analytics | 0,3 s | 0,4 s | spełnione |
| /budgets | 0,4 s | 0,4 s | spełnione |
| /goals | 0,3 s | 0,4 s | spełnione |
| /recurring-payments | 0,4 s | 0,4 s | spełnione |

Wynik Performance w Lighthouse dla `/dashboard`: 100/100 lokalnie. Pomiar lokalny pokazuje wpływ dużej ilości danych, a pomiar produkcyjny wpływ internetu, HTTPS i słabszego serwera. Wszystkie widoki ładują się w czasie poniżej 0,5 s, czyli z czterokrotnym zapasem.

## 5. Import i eksport

| Operacja | Czas | Wynik | Limit |
|---|---|---|---|
| Import CSV 1000 wierszy (PLN) | 0,21 s | 1000 zaimportowanych (201) | 60 s (frontend) |
| Import CSV 1000 wierszy (co 4. wiersz w walucie obcej, 180 par waluta–data, kursy z NBP) | 4,4 s | 1000 zaimportowanych (201) | 60 s (frontend) |
| Eksport CSV, 24 miesiące (ok. 23 000 wierszy, 1,52 MB) | 0,52 s (mediana z 3: 595 / 518 / 481 ms) | 200 | 60 s (frontend) |
| Eksport PDF, jeden miesiąc (32 kB) | 0,012 s (mediana z 5; pierwszy 132 ms) | 200 | 60 s (frontend) |

Pamięć backendu po eksportach: 436–444 MiB z 768 MiB (58%), bez skoków.

Wnioski:
- Najdłuższa operacja to import z walutami obcymi (4,4 s), bo dla każdej pary waluta–data aplikacja pobiera kurs z NBP. Mieści się w limicie frontendu z dużym zapasem.
- Eksport 1,5 MB CSV nie zwiększa wyraźnie zużycia pamięci.
- Zobowiązania z T-081, T-087, T-099 i T-100 (czasy importu i eksportu w limicie 60 s) są spełnione.

## 6. Zasoby serwera (VPS 4 GB)

| Wskaźnik | Wartość |
|---|---|
| Pamięć serwera | 3,7 GiB łącznie; zajęte 1,2 GiB; dostępne 2,5 GiB; swap 2 GiB prawie nieużywany |
| Backend: pamięć / limit | 421 MiB / 768 MiB (55%) |
| Baza, frontend, Nginx, certbot | 101 MiB, 64 MiB, 5 MiB, 35 MiB |
| Restarty i zabicia z braku pamięci | 0 (`OOMKilled=false`, `restarts=0` dla wszystkich kontenerów) |
| Czas budowania obrazów backendu i frontendu bez pamięci podręcznej (serwer, 2 vCore) | 4 min 24 s |
| Rozmiary obrazów | backend 478 MB, frontend 330 MB, Nginx 102 MB, PostgreSQL 435 MB, certbot 292 MB |

**Decyzja o limicie pamięci backendu: zostaje 768M.** Najwyższe zużycie w pomiarach wyniosło 444 MiB lokalnie (58%) i 421 MiB na serwerze (55%), a próg zmiany to 85%. Żaden kontener nie został zabity z braku pamięci. Komentarz w `docker-compose.prod.yml` dokumentuje sprawdzenie.

## 7. Trafność modułu AI

Pomiar:
- **zestaw:** 120 zmyślonych opisów (100 wydatków, 20 przychodów), 3 poziomy trudności (easy 48, medium 40, hard 32); poprawne kategorie nadał ręcznie autor;
- **model:** `gemini-3.1-flash-lite`, płatny plan (Tier 1);
- **sposób:** wywołania `POST /api/v1/ai/suggest-category` w tempie 1 żądanie na 1,1 s.

| Tryb | Trafne | Brak podpowiedzi | Błędne | Źródło odpowiedzi |
|---|---|---|---|---|
| Gemini (z awaryjnymi słowami kluczowymi) | 114 (95,0%) | 1 (0,8%) | 5 (4,2%) | AI 119, brak 1 |
| Same słowa kluczowe (punkt odniesienia) | 50 (41,7%) | 68 (56,7%) | 2 (1,7%) | słowa kluczowe 52, brak 68 |

Trafność według poziomu trudności:

| Poziom | Gemini | Słowa kluczowe |
|---|---|---|
| easy (48) | 100% | 100% |
| medium (40) | 90,0% | 2,5% |
| hard (32) | 93,8% | 3,1% |

Czas odpowiedzi:

| Przypadek | p50 | p95 | Średnia |
|---|---|---|---|
| Gemini bez pamięci podręcznej (przebieg 1) | — | ok. 1 s (90% odpowiedzi poniżej 0,9–1,0 s; maks. 2,4 s) | ok. 0,8 s |
| Gemini z pamięcią podręczną (przebieg 2, źródło AI) | 11 ms | 12 ms | 10 ms |
| Same słowa kluczowe | 18 ms | 26 ms | 19 ms |

Czas przebiegu 1 wyliczono z łącznego podsumowania k6 (241 żądań: logowanie oraz przebiegi 1 i 2).

Wniosek z porównania: słowa kluczowe rozpoznają tylko proste opisy (easy 100%). Przy opisach średnich i trudnych prawie nigdy nie podpowiadają (brak podpowiedzi w 97,5% i 90,6% przypadków), ale rzadko się mylą (2 błędy na 120). Gemini podnosi trafność ogółem z 41,7% do 95,0%. Kosztem jest czas: około 0,8 s bez pamięci podręcznej wobec około 20 ms dla słów kluczowych. Pamięć podręczna sprowadza powtórne zapytania do około 10 ms.

Analiza błędów: część pomyłek wynika z niejednoznacznych opisów, a nie z błędu modelu:
- „Wyjście na piwo”: oczekiwane Restauracje, otrzymane Rozrywka;
- „Naprawa pralki”: oczekiwane Inne wydatki, otrzymane Rachunki;
- „Paczkomat przesyłka”: oczekiwane Inne wydatki, otrzymane Transport;
- „Weterynarz dla psa”: oczekiwane Inne wydatki, otrzymane Zdrowie;
- „Zlecenie: projekt strony WWW”: oczekiwane Wynagrodzenie, otrzymane Inne przychody.

Część z nich człowiek też zaklasyfikowałby jak model.

Koszt: całe zużycie klucza w ostatnich 28 dniach to 248 żądań, 34 060 tokenów wejściowych i 4 196 wyjściowych. Przy cenie 0,25 USD za 1 mln tokenów wejściowych i 1,50 USD za 1 mln wyjściowych daje to około 0,015 USD. Pomiar był więc praktycznie bezpłatny.

Ograniczenia:
- poprawne kategorie ustalił autor;
- zestaw jest mały (120 opisów);
- jeden przebieg modelu, a odpowiedzi modeli językowych bywają niedeterministyczne.

## 8. Pokrycie testami

| Część | Instrukcje / Statements | Gałęzie | Linie | Liczba testów |
|---|---|---|---|---|
| Backend (JaCoCo) | 99% (73 nietrafionych z 10 508) | 94% (25 z 440) | 99% (22 z 2 220) | 1109 |
| Frontend (Vitest, V8) | 98,95% (2947 z 2978) | 96,7% (1381 z 1428) | 98,97% (2888 z 2918) | 1827 (175 plików) |

Najniżej pokryte pakiety backendu:
- `pl.saldo`, 37%: klasa startowa, której testy nie uruchamiają;
- gałęzie w `shared.error` (66%), `ai.infrastructure` (73%) i `currency.infrastructure` (75%): obsługa rzadkich błędów usług zewnętrznych (Gemini, NBP).

## 9. Analiza statyczna (SonarQube)

| Projekt | Quality Gate | Blocker | High | Medium | Low | Zaakceptowane | Pokrycie | Duplikacje |
|---|---|---|---|---|---|---|---|---|
| saldo-backend (7,6 tys. linii) | Passed | 0 | 0 | 2 | 1 | 1 | 98,2% | 0,9% |
| saldo-frontend (13 tys. linii) | Passed | 0 | 0 | 1 | 0 | 2 | 98,3% | 0,3% |

Wymaganie „brak problemów Critical/Blocker” jest spełnione. W SonarQube 26.x poziom High odpowiada dawnemu Critical.

Zaakceptowane z uzasadnieniem:
- **backend, „wyłączona ochrona CSRF” (High, `SecurityConfiguration`):** API uwierzytelnia się wyłącznie tokenem JWT w nagłówku `Authorization`, który dodaje kod frontendu, a nie przeglądarka automatycznie. Backend nie czyta ciasteczek, więc atak CSRF go nie dotyczy;
- **frontend, `tabIndex` na kontenerze tabeli (2×, Medium):** przewijany poziomo kontener (`role="region"`, `aria-label`) musi być osiągalny klawiaturą. Wymaga tego WCAG 2.1.1 i reguła axe „scrollable-region-focusable” sprawdzana w T-089.

Pozostawione otwarte (bez wpływu na działanie):
- **brak `@Autowired`** przy jednym z dwóch konstruktorów `CategorySuggestionCache` (Medium);
- **brak `equals`/`hashCode` dla tablicy w rekordzie `PdfReport`** (Medium): obiekt nie jest porównywany;
- **brak pliku weryfikacji sum kontrolnych zależności Gradle** (Low);
- **wyrażenie regularne `/\/+$/` w `client.ts`** (Medium): działa na stałej konfiguracji, a nie na tekście użytkownika.

Ograniczenia:
- SonarQube Community Build nie analizuje podatności typu SQL injection i XSS. Częściowo pokrywają je testy i skan ZAP z T-104 oraz CSP.
- Ostrzeżenie „Missing blame information” dotyczyło plików niezacommitowanych w chwili skanu i nie wpływa na wyniki.

## 10. Ograniczenia i kierunki rozwoju

- Test obciążenia wykonano w jednym przebiegu (planowano trzy).
- k6 i aplikacja działały na jednym laptopie, a pomiar lokalny nie obejmuje opóźnień sieci (te pokazuje pomiar Lighthouse na produkcji).
- Jedno konto z równomiernie rozłożonymi danymi; brak testu wytrzymałościowego.
- Endpointy AI nie były objęte testem obciążenia (limit `ai_zone` i koszt).
- Kierunki rozwoju:
  - osobny generator obciążenia (k6 działał na laptopie, a staging dzieli serwer z produkcją);
  - skan SonarQube i pomiar pokrycia w CI;
  - weryfikacja sum kontrolnych zależności Gradle;
  - większy zestaw do pomiaru AI z etykietami nadanymi przez kilka osób.

## 11. Środowisko testowe (staging, T-106)

Powtórzenie krótkiego przebiegu k6 i pomiaru Lighthouse na `https://test.saldo-app.pl`: ten sam serwer VPS co produkcja, osobna baza i osobne sekrety (`docs/deployment.md`). Staging działa tylko w czasie testów.

Różnice względem sekcji 3–4:
- k6 działał na laptopie przez internet, więc wynik zawiera opóźnienie łącza;
- serwer ma 2 vCore wspólne z produkcją;
- konto testowe prawie bez danych (poza transakcjami dodanymi przez test), a w sekcjach 3–4 było ok. 23 000 transakcji; wynik nie jest wprost porównywalny;
- jeden przebieg po teście dymnym; Gemini wyłączony (`/ai/*` poza testem).

### 11.1 Test obciążenia REST (k6)

Profil jak w sekcji 3. Wymaganie: p95 < 200 ms.

| Endpoint | p50 | p95 | Maks. | Wymaganie p95 < 200 ms |
|---|---|---|---|---|
| `GET /dashboard/summary` | 57,1 ms | 84,9 ms | 130,8 ms | spełnione |
| `GET /savings-goals` | 51,8 ms | 73,3 ms | 120,8 ms | spełnione |
| `GET /transactions?page=0&size=5` (ostatnie) | 60,0 ms | 94,5 ms | 161,5 ms | spełnione |
| `GET /budget-limits/usage` | 52,1 ms | 73,7 ms | 126,1 ms | spełnione |
| `GET /transactions` (15 wierszy, filtr 90 dni) | 53,0 ms | 75,6 ms | 217,6 ms | spełnione |
| `GET /analytics/monthly-balance` | 48,9 ms | 67,3 ms | 170,0 ms | spełnione |
| `GET /analytics/category-distribution` | 49,9 ms | 68,2 ms | 173,1 ms | spełnione |
| `POST /transactions` | 52,5 ms | 79,5 ms | 193,7 ms | spełnione |
| `POST /auth/login` | 550,8 ms | 681,5 ms | 693,3 ms | nie (BCrypt, uzasadnienie w sekcji 3) |
| **Wszystkie żądania** | 53,0 ms | 80,5 ms | 693,3 ms | spełnione |

Podsumowanie: 5585 żądań w 3 min 54 s (23,8 żądania/s), błędy 0 z 5585 (0,00%). Pamięć backendu stagingu po teście: 438 MiB z 768 MiB (57%). Szczytowego zużycia procesora i pamięci w trakcie testu nie zapisano.

Wnioski:
- Mediany są wyższe niż w sekcji 3 (49–60 ms zamiast 5–47 ms), głównie przez opóźnienie łącza laptop–serwer. p95 endpointów danych (67–95 ms) mieści się w wymaganiu z ponad dwukrotnym zapasem także przez internet.
- Logowanie jest wolniejsze niż lokalnie (p95 682 ms zamiast 223 ms), bo BCrypt działa na 2 vCore serwera wspólnych z produkcją.

### 11.2 Widoki (Lighthouse, LCP)

Mediana LCP z 3 przebiegów, tryb Desktop, wymaganie < 2 s.

| Widok | LCP (mediana) | Wymaganie < 2 s |
|---|---|---|
| /dashboard | 0,3 s | spełnione |
| /transactions | 0,3 s | spełnione |
| /analytics | 0,3 s | spełnione |
| /budgets | 0,3 s | spełnione |
| /goals | 0,3 s | spełnione |
| /recurring-payments | 0,3 s | spełnione |

Wszystkie trzy przebiegi każdego widoku dały 0,3 s, a wynik Performance wyniósł 100/100 dla każdego widoku.

### 11.3 Pamięć serwera przy dwóch działających zestawach

| Wskaźnik | Wartość |
|---|---|
| Pamięć serwera | 3,7 GiB łącznie; po zatrzymaniu stagingu zajęte 1,1 GiB, dostępne 2,6 GiB, swap 241 MiB z 2 GiB |
| Backend produkcji / limit | 283 MiB / 768 MiB (37%) |
| Backend stagingu / limit | 438 MiB / 768 MiB (57%) |
| Baza produkcji, baza stagingu, frontend stagingu | 44 MiB, 80 MiB, 61 MiB |
| Wszystkie kontenery obu zestawów (8) | ok. 978 MiB, w tym staging ok. 580 MiB |
| Restarty i zabicia z braku pamięci | 0 (`OOMKilled=false`, `restarts=0` dla ośmiu kontenerów) |

Wniosek: oba zestawy razem zajmują poniżej 1 GiB z 3,7 GiB serwera, bez restartów i zabić z braku pamięci. Staging dodaje ok. 580 MiB, więc zostaje uruchamiany tylko na czas testów i wdrożeń.
