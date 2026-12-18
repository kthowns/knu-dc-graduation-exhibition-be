import { SUMMARY_TREND_STATS } from './lib/config.js';
import { fetchTestData } from './lib/data.js';
import { runProjectsOnly } from './lib/scenarios.js';

export const options = {
  summaryTrendStats: SUMMARY_TREND_STATS,
  scenarios: {
    load_projects: {
      executor: 'ramping-arrival-rate',
      startRate: 1,
      timeUnit: '1s',
      preAllocatedVUs: 6,
      maxVUs: 25,
      stages: [
        { target: 3, duration: '2m' },
        { target: 3, duration: '10m' },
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
  runProjectsOnly(data);
}
