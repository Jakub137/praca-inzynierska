import http from "k6/http";
import { BASE_URL, authHeaders, daysAgo, loginOnce } from "./common.js";

// STEP=import-pln | import-mixed | export (set with -e STEP=...)
const STEP = __ENV.STEP;
const ROWS = 1000;
const FRONTEND_IMPORT_LIMIT_MS = 60000;
const CATEGORIES = [
  "Artykuły spożywcze",
  "Rozrywka",
  "Rachunki",
  "Transport",
  "Zdrowie",
  "Restauracje",
  "Odzież",
  "Inne wydatki",
];
const FOREIGN_CURRENCIES = ["EUR", "USD", "GBP", "CHF"];

export const options = {
  scenarios: {
    heavy: {
      executor: "per-vu-iterations",
      vus: 1,
      iterations: 1,
      maxDuration: "20m",
    },
  },
};

export function setup() {
  return { token: loginOnce() };
}

// "mixed": every 4th row in a foreign currency, dates spread over 90 days (rates are fetched one by one).
function buildCsv(mixed) {
  const lines = ["Date;Type;Category;Description;Original Amount;Currency"];
  const pairs = new Set();
  for (let i = 0; i < ROWS; i++) {
    const foreign = mixed && i % 4 === 0;
    const currency = foreign ? FOREIGN_CURRENCIES[(i / 4) % 4] : "PLN";
    const date = daysAgo(1 + ((i * 7) % 90));
    const amount = `${10 + (i % 90)},${String(i % 100).padStart(2, "0")}`;
    if (foreign) {
      pairs.add(`${currency}|${date}`);
    }
    lines.push(
      `${date};EXPENSE;${CATEGORIES[i % CATEGORIES.length]};Import k6 ${i};${amount};${currency}`,
    );
  }
  return { csv: lines.join("\n"), distinctPairs: pairs.size };
}

function runImport(token, mixed) {
  const { csv, distinctPairs } = buildCsv(mixed);
  const res = http.post(
    `${BASE_URL}/transactions/import`,
    { file: http.file(csv, "import.csv", "text/csv") },
    {
      headers: { Authorization: `Bearer ${token}` },
      timeout: "180s",
      tags: { endpoint: "import" },
    },
  );
  const ms = Math.round(res.timings.duration);
  console.log(
    `T105;${STEP};status=${res.status};ms=${ms};frontend_limit_ms=${FRONTEND_IMPORT_LIMIT_MS};within_limit=${ms < FRONTEND_IMPORT_LIMIT_MS};foreign_currency_date_pairs=${distinctPairs};body=${String(res.body).slice(0, 200)}`,
  );
}

function runExport(token) {
  const dateFrom = daysAgo(730);
  const dateTo = daysAgo(0);
  for (let run = 1; run <= 3; run++) {
    const res = http.get(
      `${BASE_URL}/reports/transactions/csv?dateFrom=${dateFrom}&dateTo=${dateTo}`,
      {
        headers: authHeaders(token),
        responseType: "binary",
        timeout: "180s",
        tags: { endpoint: "export_csv" },
      },
    );
    console.log(
      `T105;export-csv;run=${run};status=${res.status};ms=${Math.round(res.timings.duration)};bytes=${res.body.byteLength}`,
    );
  }
  const month = daysAgo(0).slice(0, 7);
  for (let run = 1; run <= 5; run++) {
    const res = http.get(`${BASE_URL}/reports/monthly/pdf?month=${month}`, {
      headers: authHeaders(token),
      responseType: "binary",
      timeout: "180s",
      tags: { endpoint: "export_pdf" },
    });
    console.log(
      `T105;export-pdf;run=${run};status=${res.status};ms=${Math.round(res.timings.duration)};bytes=${res.body.byteLength}`,
    );
  }
}

export default function (data) {
  if (STEP === "import-pln") {
    runImport(data.token, false);
  } else if (STEP === "import-mixed") {
    runImport(data.token, true);
  } else if (STEP === "export") {
    runExport(data.token);
  } else {
    console.log("T105;error;set -e STEP=import-pln|import-mixed|export");
  }
}
