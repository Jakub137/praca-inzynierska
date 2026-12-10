# Raport z audytu dostępności WCAG 2.1 AA (T-089)

Aplikacja Saldo, frontend. Zakres: przegląd automatyczny, pomiar kontrastu i przegląd czytnikiem ekranu. Klawiaturę i widoczność fokusu opisuje osobny audyt (T-088).

## 1. Zakres

- Trasy: `/login`, `/register`, `/forgot-password`, `/reset-password`, `/dashboard`, `/transactions`, `/budgets`, `/goals`, `/recurring-payments`, `/analytics`. Trasa `/` nie ma własnego widoku i tylko przekierowuje.
- Okna i panele: dodawanie, edycja i usuwanie transakcji, import CSV, limit, nowy cel, wpłata na cel, płatność cykliczna, ustawienia konta (trzy zakładki), powiadomienia, kursy walut, szuflada menu na wąskim ekranie.
- Motywy: jasny i ciemny.

## 2. Narzędzia i wersje

| Narzędzie | Wersja | Do czego |
|---|---|---|
| axe-core | 4.14.1 | testy automatyczne w Vitest (jsdom), reguły `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa` |
| Lighthouse (Chromium) | 13.5.0 | wynik kategorii „Dostępność” dla 9 tras w obu motywach |
| Orca | 46.1 | przegląd czytnikiem ekranu |
| Firefox | 161.0 | przeglądarka do czytnika, powiększenia i ruchu |
| Chromium | 158.0.0.0 | Lighthouse |
| Data pomiarów | 2026-12-10 | |

## 3. Wyniki według kryteriów

| Kryterium WCAG 2.1 | Wynik | Gdzie sprawdzone |
|---|---|---|
| 1.1.1 Treść nietekstowa (ikony, wykresy) | spełnione | test axe, Orca |
| 1.3.1 Informacje i relacje | spełnione | test axe, Orca |
| 1.4.1 Użycie koloru | spełnione | Orca (statusy limitów mają tekst) |
| 1.4.3 Kontrast (minimalny) | spełnione po naprawie (U-1) | `themeTokens.test.ts` (23 pary tekstu w każdym motywie), Lighthouse |
| 1.4.4 Zmiana rozmiaru tekstu (200%) | spełnione | przegląd w Firefoksie |
| 1.4.10 Dopasowanie do ekranu (320 px) | spełnione | przegląd w Firefoksie |
| 1.4.11 Kontrast elementów nietekstowych | spełnione | `themeTokens.test.ts` (22 pary grafiki w każdym motywie), Lighthouse |
| 1.4.13 Treść po najechaniu lub fokusie | spełnione (Esc zamyka dymek wykresu) | przegląd w Firefoksie (dymki wykresów) |
| 2.4.1 Obejście bloków | spełnione | Lighthouse (audyt obejścia bloków), Orca (regiony i nawigacja „Menu główne”) |
| 2.4.2 Tytuł strony | spełnione | Lighthouse |
| 2.4.6 Nagłówki i etykiety | spełnione | Orca (nazwy regionów, pól i przycisków) |
| 3.2.2 Zmiana ustawień | spełnione (wybór okresu strzałkami od razu zmienia dane, ale fokus zostaje na polu, a strona się nie zmienia) | Orca (zmiana okresu w analityce) |
| 3.3.1 Identyfikacja błędu, 3.3.2 Etykiety, 3.3.3 Sugestia poprawy | spełnione | testy axe z błędami pól, Orca |
| 4.1.2 Nazwa, rola, wartość | spełnione | testy axe (reguła `button-name` dla przycisków z ikoną), Orca |
| 4.1.3 Komunikaty o stanie | spełnione po naprawie (U-2); uwaga: `/forgot-password`, U-3 | Orca (toasty, banery, szkielety) |
| 2.3.3 Animacja wywołana interakcją (poziom AAA, spoza celu AA) | spełnione | przegląd w Firefoksie z ograniczonym ruchem |

### Wyniki Lighthouse (kategoria „Dostępność”, tryb Desktop)

| Trasa | Motyw jasny | Motyw ciemny |
|---|---|---|
| `/login` | 100 | 100 |
| `/register` | 100 | 100 |
| `/forgot-password` | 100 | 100 |
| `/dashboard` | 100 | 100 |
| `/transactions` | 96 → 100 (U-1) | 96 → 100 (U-1) |
| `/budgets` | 100 | 100 |
| `/goals` | 100 | 100 |
| `/recurring-payments` | 100 | 100 |
| `/analytics` | 100 | 100 |

## 4. Znalezione usterki

| Nr | Gdzie | Kryterium | Opis | Rozwiązanie albo uzasadnienie |
|---|---|---|---|---|
| U-1 | `/transactions`, stronicowanie: „Poprzednia” na 1. stronie, „Następna” na ostatniej | 1.4.3 Kontrast (minimum) | Niedostępny krok był zwykłym szarym tekstem (`<span>`) z kontrastem ok. 2,6:1 (jasny) i 3,4:1 (ciemny); Lighthouse 96 w obu motywach | Naprawione w T-089: nieaktywny link (`role="link"`, `aria-disabled="true"`, bez `href`), czytnik ogłasza „niedostępny”, klawisz Tab go pomija; Lighthouse po naprawie: 100 w obu motywach, także na ostatniej stronie |
| U-2 | Okna dialogowe z zapisem (np. „Dodaj wydatek”), toast po zapisie | 4.1.3 Komunikaty o stanie | Toast „Transakcja została zapisana pomyślnie” nie był czytany przez czytnik: tekst trafiał do obszaru `role="status"`, gdy okno modalne było jeszcze otwarte, a reszta strony nieaktywna (inert). Ten sam toast bez okna (eksport CSV) był czytany | Naprawione w T-089: tekst wstawiany w efekcie `ToastProvider`, po zamknięciu okna; test regresji w `ToastProvider.test.tsx`. Orca po naprawie odczytuje toasty po dodaniu i usunięciu transakcji, po zapisie limitu i po zapisie preferencji |
| U-3 | Wygaśnięcie sesji (po 24 h albo po usunięciu ciasteczka) | — (użyteczność) | Aplikacja przenosi na `/login` bez komunikatu o wygaśnięciu sesji | Pozostawione świadomie: przekierowanie na nową stronę nie jest komunikatem o stanie (4.1.3), czytnik odczytuje tytuł „Logowanie”; token jest ważny 24 h, więc 2.2.1 spełnia wyjątek „20 godzin”. Komunikat „Sesja wygasła. Zaloguj się ponownie.” na stronie logowania — kierunek rozwoju |

## 5. Ograniczenia

- axe-core działa w jsdom, który nie liczy układu strony ani kolorów, więc reguła kontrastu jest w nim wyłączona. Kontrast sprawdza test wartości tokenów (`themeTokens.test.ts`, wzór WCAG) i Lighthouse na prawdziwych stronach.
- Testy axe uruchamiają się w jednym motywie: motyw zmienia tylko zmienne CSS, nie strukturę HTML ani atrybuty ARIA. Oba motywy obejmują test tokenów, Lighthouse i przegląd ręczny.
- Przegląd czytnikiem ekranu objął jedną kombinację (Orca z Firefoksem na Linuksie). Inne czytniki (NVDA, VoiceOver) nie były sprawdzane.
- Automatyczne narzędzia wykrywają tylko część problemów dostępności; wynik Lighthouse 100 nie oznacza zgodności z WCAG.
- Na `/forgot-password` po wysłaniu formularza fokus przechodzi na nagłówek „Sprawdź skrzynkę e-mail”; Orca czasem najpierw kończy odczyt „Wysyłanie…” z przycisku i nagłówek pada dopiero po strzałce. Komunikat jest dostępny (ma fokus), ale nie zawsze odczytany od razu.
- Szerokość 320 px sprawdzono na `/dashboard`, powiększenie 200% na `/transactions`; pozostałe widoki korzystają z tego samego układu (`AppShell`) i tych samych komponentów.
- Przycisk „Anuluj” i inne przyciski z tekstem mają ramkę o kontraście poniżej 3:1 w jasnym motywie; identyfikuje je tekst (decyzja z T-006), więc nie wchodzą do pomiaru.
