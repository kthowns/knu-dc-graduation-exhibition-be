import { rpsToRatePerMinute, SUMMARY_TREND_STATS } from './lib/config.js';
import { fetchTestData } from './lib/data.js';
import { AVG_REQUESTS_PER_MIXED_ITER, runMixedJourney } from './lib/scenarios.js';

const RATE_1_RPS = rpsToRatePerMinute(1, AVG_REQUESTS_PER_MIXED_ITER);
const RATE_3_RPS = rpsToRatePerMinute(3, AVG_REQUESTS_PER_MIXED_ITER);

export const options = {
  summaryTrendStats: SUMMARY_TREND_STATS,
  scenarios: {
    load_mixed: {
      executor: 'ramping-arrival-rate',
      startRate: RATE_1_RPS,
      timeUnit: '1m',
      preAllocatedVUs: 8,
      maxVUs: 30,
      stages: [
        { target: RATE_3_RPS, duration: '2m' },
        { target: RATE_3_RPS, duration: '10m' },
      ],
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<=200', 'p(99)<=500'],
    http_4xx_responses: ['count==0'],
    http_5xx_responses: ['count==0'],
    dropped_iterations: ['count==0'],
  },
};

export function setup() {
  return fetchTestData();
}

export default function (data) {
  runMixedJourney(data);
}
