import http from "k6/http";
import { check, sleep } from "k6";
import { BASE_URL, authHeaders, daysAgo, loginOnce } from "./common.js";

// Requirement (chapter 3): REST p95 < 200 ms. Every measured endpoint has its own tag and threshold.
const ENDPOINTS = [
  "dashboard_summary",
  "dashboard_goals",
  "dashboard_recent",
  "dashboard_budgets",
  "transactions_list",
  "monthly_balance",
  "category_distribution",
  "create_transaction",
  "login",
];

function buildThresholds() {
  const thresholds = {
    checks: ["rate>0.99"],
    http_req_failed: ["rate<0.01"],
  };
  for (const name of ENDPOINTS) {
    thresholds[`http_req_duration{endpoint:${name}}`] = ["p(95)<200"];
  }
  return thresholds;
}

const SUMMARY_STATS = ["avg", "med", "p(90)", "p(95)", "max"];

// SMOKE=1: one pass of every function (checks the scripts and the account before the real run).
const SMOKE = __ENV.SMOKE === "1";

export const options = SMOKE
  ? {
      scenarios: {
        smoke: {
          executor: "shared-iterations",
          vus: 1,
          iterations: 1,
          exec: "smoke",
        },
      },
      summaryTrendStats: SUMMARY_STATS,
    }
  : {
      scenarios: {
        // Up to 20 users browsing at the same time (about one page every 3 s each).
        browse: {
          executor: "ramping-vus",
          exec: "browse",
          startVUs: 0,
          stages: [
            { duration: "30s", target: 20 },
            { duration: "3m", target: 20 },
            { duration: "20s", target: 0 },
          ],
          gracefulRampDown: "10s",
        },
        // 5 users adding transactions in parallel with the browsing (starts when the ramp-up ends).
        create: {
          executor: "constant-vus",
          exec: "create",
          vus: 5,
          duration: "3m",
          startTime: "30s",
        },
        // 6 logins per minute: below the auth_zone limit (10 requests/min + burst 10 per address).
        login: {
          executor: "constant-arrival-rate",
          exec: "login",
          rate: 6,
          timeUnit: "1m",
          duration: "3m",
          preAllocatedVUs: 1,
          startTime: "30s",
        },
      },
      thresholds: buildThresholds(),
      summaryTrendStats: SUMMARY_STATS,
    };

// Runs once: one login (shared token) and the expense categories of the account.
export function setup() {
  const token = loginOnce();
  const res = http.get(`${BASE_URL}/categories`, {
    headers: authHeaders(token),
    tags: { endpoint: "setup_categories" },
  });
  const expenseIds = res
    .json()
    .filter((category) => category.type === "EXPENSE")
    .map((category) => category.id);
  return { token, expenseIds };
}

function get(path, token, endpoint) {
  return [
    "GET",
    `${BASE_URL}${path}`,
    null,
    { headers: authHeaders(token), tags: { endpoint } },
  ];
}

function expectOk(res) {
  check(res, { "status 200": (r) => r.status === 200 });
}

function randomInt(max) {
  return Math.floor(Math.random() * max);
}

export function browse(data) {
  // The widgets of the main page, requested in parallel like the browser does (AI endpoints left out).
  const dashboard = http.batch([
    get("/dashboard/summary", data.token, "dashboard_summary"),
    get("/savings-goals", data.token, "dashboard_goals"),
    get("/transactions?page=0&size=5", data.token, "dashboard_recent"),
    get("/budget-limits/usage", data.token, "dashboard_budgets"),
  ]);
  dashboard.forEach(expectOk);
  sleep(1 + Math.random() * 2);

  // The transactions page: 15 rows, half of the visits with a date filter (the last 90 days).
  const page = randomInt(30);
  const filter =
    Math.random() < 0.5 ? `&dateFrom=${daysAgo(90)}&dateTo=${daysAgo(0)}` : "";
  const [list] = http.batch([
    get(`/transactions?page=${page}&size=15${filter}`, data.token, "transactions_list"),
  ]);
  expectOk(list);
  sleep(1 + Math.random() * 2);

  // The analytics page: monthly balance (6 months) and the category distribution (90 days).
  const charts = http.batch([
    get("/analytics/monthly-balance?months=6", data.token, "monthly_balance"),
    get(
      `/analytics/category-distribution?dateFrom=${daysAgo(90)}&dateTo=${daysAgo(0)}`,
      data.token,
      "category_distribution",
    ),
  ]);
  charts.forEach(expectOk);
  sleep(1 + Math.random() * 2);
}

export function create(data) {
  const body = {
    amount: 5 + randomInt(300) + randomInt(100) / 100,
    currency: "PLN",
    categoryId: data.expenseIds[randomInt(data.expenseIds.length)],
    date: daysAgo(randomInt(30)),
    description: "k6 load test",
    type: "EXPENSE",
  };
  const res = http.post(`${BASE_URL}/transactions`, JSON.stringify(body), {
    headers: authHeaders(data.token),
    tags: { endpoint: "create_transaction" },
  });
  check(res, { "status 201": (r) => r.status === 201 });
  sleep(1);
}

export function login() {
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email: __ENV.EMAIL, password: __ENV.PASSWORD }),
    {
      headers: { "Content-Type": "application/json" },
      tags: { endpoint: "login" },
    },
  );
  check(res, { "status 200": (r) => r.status === 200 });
}

export function smoke(data) {
  browse(data);
  create(data);
  login();
}
