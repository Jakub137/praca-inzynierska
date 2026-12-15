import http from "k6/http";
import { sleep } from "k6";
import { SharedArray } from "k6/data";
import { BASE_URL, authHeaders, loginOnce } from "./common.js";

const dataset = new SharedArray("ai-dataset", () =>
  JSON.parse(open("./ai-dataset.json")),
);

const MODE = __ENV.MODE || "gemini";
const PASS2 = __ENV.PASS2 === "yes";
// 1.1 s between requests: ai_zone allows 60 requests per minute (burst 30) per address.
const PAUSE_SECONDS = Number(__ENV.PAUSE_SECONDS || "1.1");
const LEVELS = ["easy", "medium", "hard"];

export const options = {
  scenarios: {
    ai: {
      executor: "per-vu-iterations",
      vus: 1,
      iterations: 1,
      maxDuration: "30m",
    },
  },
};

export function setup() {
  return { token: loginOnce() };
}

function emptyCounts() {
  return { n: 0, ok: 0, none: 0, wrong: 0, http: 0 };
}

function percent(part, whole) {
  return whole === 0 ? "n/a" : `${((100 * part) / whole).toFixed(1)}%`;
}

function percentile(sorted, p) {
  if (sorted.length === 0) {
    return "n/a";
  }
  return Math.round(sorted[Math.max(0, Math.ceil((p / 100) * sorted.length) - 1)]);
}

function timeStats(values) {
  const sorted = [...values].sort((a, b) => a - b);
  const avg =
    sorted.length === 0
      ? "n/a"
      : Math.round(sorted.reduce((sum, v) => sum + v, 0) / sorted.length);
  return `n=${sorted.length} p50=${percentile(sorted, 50)} p95=${percentile(sorted, 95)} avg=${avg} max=${sorted.length === 0 ? "n/a" : Math.round(sorted[sorted.length - 1])}`;
}

function describe(counts) {
  return `n=${counts.n} trafne=${counts.ok} (${percent(counts.ok, counts.n)}) brak_podpowiedzi=${counts.none} (${percent(counts.none, counts.n)}) bledne=${counts.wrong} (${percent(counts.wrong, counts.n)}) blad_http=${counts.http}`;
}

function runPass(token, pass) {
  const total = emptyCounts();
  const byLevel = { easy: emptyCounts(), medium: emptyCounts(), hard: emptyCounts() };
  const bySource = { AI: 0, KEYWORDS: 0, none: 0 };
  const times = [];
  const timesBySource = { AI: [], KEYWORDS: [], none: [] };
  const wrong = [];

  for (const item of dataset) {
    const res = http.post(
      `${BASE_URL}/ai/suggest-category`,
      JSON.stringify({ description: item.description, type: item.type }),
      { headers: authHeaders(token), tags: { endpoint: "suggest_category" } },
    );
    const counts = [total, byLevel[item.level]];
    let outcome;
    let source = "none";
    if (res.status !== 200) {
      outcome = "http";
    } else {
      const body = res.json();
      source = body.source || "none";
      if (body.categoryName === null || body.categoryName === undefined) {
        outcome = "none";
      } else if (body.categoryName === item.expected) {
        outcome = "ok";
      } else {
        outcome = "wrong";
        wrong.push(
          `BLAD;${item.level};${item.description};oczekiwana=${item.expected};otrzymana=${body.categoryName};zrodlo=${source}`,
        );
      }
    }
    for (const c of counts) {
      c.n += 1;
      c[outcome] += 1;
    }
    bySource[source] += 1;
    if (res.status === 200) {
      times.push(res.timings.duration);
      timesBySource[source].push(res.timings.duration);
    }
    sleep(PAUSE_SECONDS);
  }

  console.log(`T105;ai;tryb=${MODE};przebieg=${pass};ogolem;${describe(total)}`);
  for (const level of LEVELS) {
    console.log(`T105;ai;tryb=${MODE};przebieg=${pass};poziom=${level};${describe(byLevel[level])}`);
  }
  console.log(
    `T105;ai;tryb=${MODE};przebieg=${pass};zrodlo;AI=${bySource.AI} KEYWORDS=${bySource.KEYWORDS} brak=${bySource.none}`,
  );
  console.log(`T105;ai;tryb=${MODE};przebieg=${pass};czas_ms;wszystkie;${timeStats(times)}`);
  for (const source of ["AI", "KEYWORDS", "none"]) {
    console.log(
      `T105;ai;tryb=${MODE};przebieg=${pass};czas_ms;zrodlo=${source};${timeStats(timesBySource[source])}`,
    );
  }
  wrong.forEach((line) => console.log(`T105;ai;tryb=${MODE};przebieg=${pass};${line}`));
}

export default function (data) {
  runPass(data.token, 1);
  if (PASS2) {
    runPass(data.token, 2);
  }
}
