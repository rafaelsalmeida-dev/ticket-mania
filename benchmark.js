import http from 'k6/http';
import { check, fail } from 'k6';
import { Counter } from 'k6/metrics';

const BASE = 'http://localhost:8080/api/v1';
const EVENT_ID = '9e4f5a3b-2d7c-4861-a472-8f9215b3c5a6';
const TICKET_TYPE = 'VIP';

const sold = new Counter('tickets_reserved');
const rejected = new Counter('tickets_rejected');
const unexpected = new Counter('unexpected_status');
const statusCount = new Counter('status_count');

http.setResponseCallback(http.expectedStatuses(200, 201, 409));

export const options = {
  scenarios: {
    high_traffic_spike: {
      executor: 'per-vu-iterations',
      vus: 500,
      iterations: 1,
      maxDuration: '30s',
    },
  },
  thresholds: {
    unexpected_status: ['count==0'],
    checks: ['rate==1.0'],
  },
};

export function setup() {
  const res = http.post(
    `${BASE}/auth/login`,
    JSON.stringify({ email: 'admin@ticketmania.com', password: 'admin123' }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  if (res.status !== 200) {
    fail(`Login falhou (${res.status}): ${res.body}`);
  }

  const token = res.json('token') || res.json('accessToken');
  if (!token) {
    fail(`Campo de token não encontrado na resposta do login: ${res.body}`);
  }

  sold.add(0);
  rejected.add(0);
  unexpected.add(0);

  return { token };
}

export default function (data) {
  const res = http.post(
    `${BASE}/orders`,
    JSON.stringify({ eventId: EVENT_ID, ticketType: TICKET_TYPE, quantity: 1 }),
    {
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${data.token}`,
      },
    }
  );

  statusCount.add(1, { status: String(res.status) });

  if (res.status === 201) {
    sold.add(1);
  } else if (res.status === 409) {
    rejected.add(1);
    if (__VU === 1) {
      console.log(`[VU 1 - 409] body=${res.body}`);
    }
  } else {
    unexpected.add(1);
    if (__VU <= 5) {
      console.log(`[VU ${__VU}] status=${res.status} error=${res.error} body=${res.body}`);
    }
  }

  check(res, {
    'status is 201 or 409': (r) => r.status === 201 || r.status === 409,
  });
}