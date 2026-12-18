import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

export const BASE_URL = (__ENV.BASE_URL || 'http://dc-exhibition-api:8080').replace(/\/+$/, '');
export const PAGE_SIZE = Number(__ENV.PAGE_SIZE || 20);
export const THINK_TIME_MIN = Number(__ENV.THINK_TIME_MIN || 0.5);
export const THINK_TIME_MAX = Number(__ENV.THINK_TIME_MAX || 1.5);
export const SUMMARY_TREND_STATS = ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'];

export const httpReqOver500ms = new Counter('http_req_over_500ms');
export const http4xxResponses = new Counter('http_4xx_responses');
export const http5xxResponses = new Counter('http_5xx_responses');

export function requestParams(name, scenario) {
  return {
    tags: {
      name,
      scenario,
    },
  };
}

export function recordResponse(res, name) {
  check(res, {
    'status is 200': (r) => r.status === 200,
  }, { name });

  if (res.timings && res.timings.duration > 500) {
    httpReqOver500ms.add(1, { name });
  }
  if (res.status >= 400 && res.status < 500) {
    http4xxResponses.add(1, { name });
  } else if (res.status >= 500 || res.status === 0) {
    http5xxResponses.add(1, { name });
  }
}

export function think() {
  const span = Math.max(0, THINK_TIME_MAX - THINK_TIME_MIN);
  sleep(THINK_TIME_MIN + Math.random() * span);
}

export function pickCycled(items, seed) {
  if (!items || items.length === 0) {
    return null;
  }
  return items[Math.abs(seed) % items.length];
}

export function rpsToRatePerMinute(targetRps, avgReqsPerIter) {
  return Math.max(1, Math.round((targetRps / avgReqsPerIter) * 60));
}
