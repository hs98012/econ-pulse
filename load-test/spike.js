import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');

export const options = {
  stages: [
    { duration: '30s', target: 10 },
    { duration: '15s', target: 200 },
    { duration: '1m', target: 200 },
    { duration: '15s', target: 10 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<2000'],
    checks: ['rate>0.95'],
  },
};

export function setup() {
  const response = http.get(`${BASE_URL}/api/v1/terms?page=0&size=100`);
  if (response.status !== 200) {
    fail(`용어 목록 조회 실패: HTTP ${response.status}`);
  }

  const terms = response.json('content');
  if (!Array.isArray(terms) || terms.length === 0) {
    fail('부하 테스트 전에 샘플 데이터를 생성해야 합니다.');
  }

  return {
    termIds: terms.map((term) => Number(term.id)),
  };
}

export default function (data) {
  const termId = data.termIds[Math.floor(Math.random() * data.termIds.length)];

  const responses = http.batch([
    ['GET', `${BASE_URL}/api/v1/terms/${termId}`, null, {
      tags: { endpoint: 'term-detail' },
    }],
    ['GET', `${BASE_URL}/api/v1/terms/${termId}/news?page=0&size=20`, null, {
      tags: { endpoint: 'related-news' },
    }],
    ['GET', `${BASE_URL}/api/v1/terms/popular?limit=20`, null, {
      tags: { endpoint: 'popular-terms' },
    }],
  ]);

  check(responses[0], {
    '스파이크 용어 상세 성공': (response) => response.status === 200,
  });
  check(responses[1], {
    '스파이크 관련 뉴스 성공': (response) => response.status === 200,
  });
  check(responses[2], {
    '스파이크 인기 용어 성공': (response) => response.status === 200,
  });

  sleep(0.1);
}
