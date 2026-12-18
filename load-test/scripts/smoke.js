import { rpsToRatePerMinute, SUMMARY_TREND_STATS } from './lib/config.js';
import { fetchTestData } from './lib/data.js';
import { AVG_REQUESTS_PER_MIXED_ITER, runMixedJourney } from './lib/scenarios.js';

export const options = {
  summaryTrendStats: SUMMARY_TREND_STATS,
  scenarios: {
    smoke: {
      executor: 'constant-arrival-rate',
      rate: rpsToRatePerMinute(1, AVG_REQUESTS_PER_MIXED_ITER),
      timeUnit: '1m',
      duration: '1m',
      preAllocatedVUs: 4,
      maxVUs: 10,
    },
  },
  thresholds: {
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
