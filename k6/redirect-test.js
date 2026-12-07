import http from "k6/http";
import { check, sleep } from "k6";
import { Trend, Rate } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";
const redirectLatency = new Trend("redirect_latency_ms", true);
const redirectErrors = new Rate("redirect_error_rate");

export const options = {
  stages: [
    { duration: "10s", target: 25 },
    { duration: "30s", target: 100 },
    { duration: "10s", target: 0 },
  ],
  thresholds: {
    http_req_failed: ["rate<0.01"],
    redirect_error_rate: ["rate<0.01"],
    redirect_latency_ms: ["p(95)<50"],
  },
};

export function setup() {
  const res = http.post(
    `${BASE_URL}/api/create`,
    JSON.stringify({ url: "https://example.com/load-test-target" }),
    { headers: { "Content-Type": "application/json" } }
  );

  check(res, {
    "setup created short URL": (r) => r.status === 200,
  });

  const body = res.json();
  return { shortCode: body.shortCode };
}

export default function (data) {
  // Disable redirect following so we measure the shortener's 302 response directly.
  const res = http.get(`${BASE_URL}/${data.shortCode}`, { redirects: 0 });
  redirectLatency.add(res.timings.duration);

  const ok = check(res, {
    "status is 302": (r) => r.status === 302,
    "has location header": (r) => Boolean(r.headers.Location),
  });

  redirectErrors.add(!ok);
  sleep(0.05);
}
