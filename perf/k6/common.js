import http from "k6/http";
import { fail } from "k6";

// Nginx of the production stack (docker-compose.prod.yml, NGINX_HTTP_PORT=8081) in front of the API.
export const BASE_URL = __ENV.BASE_URL || "http://localhost:8081/api/v1";

const DAY_MS = 24 * 60 * 60 * 1000;

export function authHeaders(token) {
  return {
    Authorization: `Bearer ${token}`,
    "Content-Type": "application/json",
  };
}

// One login for the whole run: the auth_zone limit of Nginx is 10 requests per minute per address (T-104),
// so the token is shared by every virtual user.
export function loginOnce() {
  const email = __ENV.EMAIL;
  const password = __ENV.PASSWORD;
  if (!email || !password) {
    fail("Pass the account with -e EMAIL=... -e PASSWORD=...");
  }
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email, password }),
    {
      headers: { "Content-Type": "application/json" },
      tags: { endpoint: "setup_login" },
    },
  );
  if (res.status !== 200) {
    fail(`Login failed with HTTP ${res.status}`);
  }
  return res.json("accessToken");
}

// Calendar date "YYYY-MM-DD" (UTC) n days before now; always in the past, so no date rule can reject it.
export function daysAgo(n) {
  return new Date(Date.now() - n * DAY_MS).toISOString().slice(0, 10);
}
