import { rpsToRatePerMinute, SUMMARY_TREND_STATS } from './lib/config.js';
import { fetchTestData } from './lib/data.js';
import { AVG_REQUESTS_PER_MIXED_ITER, runMixedJourney } from './lib/scenarios.js';

const RATE_5_RPS = rpsToRatePerMinute(5, AVG_REQUESTS_PER_MIXED_ITER);
const RATE_15_RPS = rpsToRatePerMinute(15, AVG_REQUESTS_PER_MIXED_ITER);
const RATE_30_RPS = rpsToRatePerMinute(30, AVG_REQUESTS_PER_MIXED_ITER);
const RATE_50_RPS = rpsToRatePerMinute(50, AVG_REQUESTS_PER_MIXED_ITER);

export const options = {
  summaryTrendStats: SUMMARY_TREND_STATS,
  scenarios: {
    stress: {
      executor: 'ramping-arrival-rate',
      startRate: RATE_5_RPS,
      timeUnit: '1m',
      preAllocatedVUs: 40,
      maxVUs: 200,
      stages: [
        { target: RATE_5_RPS, duration: '3m' },
        { target: RATE_15_RPS, duration: '3m' },
        { target: RATE_30_RPS, duration: '3m' },
        { target: RATE_50_RPS, duration: '3m' },
      ],
    },
  },
  thresholds: {
    http_req_failed: [{ threshold: 'rate<=0.01', abortOnFail: true, delayAbortEval: '1m' }],
  },
};

export function setup() {
  return fetchTestData();
}

export default function (data) {
  runMixedJourney(data);
}
