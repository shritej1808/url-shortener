// k6 load test for the redirect hot path.  Usage:
//   CODE=$(curl -s -XPOST localhost:8080/api/links -H 'Content-Type: application/json' -d '{"url":"https://example.com"}' | jq -r .code)
//   k6 run -e CODE=$CODE loadtest/redirect.js
import http from "k6/http";
import { check } from "k6";

export const options = { vus: 50, duration: "30s", thresholds: { http_req_duration: ["p(95)<50"], http_req_failed: ["rate<0.01"] } };

export default function () {
  const res = http.get(`${__ENV.BASE || "http://localhost:8080"}/${__ENV.CODE}`, { redirects: 0 });
  check(res, { "is 302": (r) => r.status === 302 });
}
