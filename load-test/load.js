import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const SEARCH_QUERY = encodeURIComponent(__ENV.SEARCH_QUERY || '부하테스트');

export const options = {
  stages: [
    { duration: '1m', target: 20 },
    { duration: '3m', target: 50 },
    { duration: '1m', target: 50 },
    { duration: '1m', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800', 'p(99)<1500'],
    checks: ['rate>0.99'],
  },
};

export function setup() {
  const terms = http.get(`${BASE_URL}/api/v1/terms?page=0&size=100`);
  if (terms.status !== 200) {
    fail(`용어 목록 조회 실패: HTTP ${terms.status}`);
  }

  const termContent = terms.json('content');
  if (!Array.isArray(termContent) || termContent.length === 0) {
    fail('부하 테스트 전에 샘플 데이터를 생성해야 합니다.');
  }

  const news = http.get(`${BASE_URL}/api/v1/news?page=0&size=100`);
  if (news.status !== 200) {
    fail(`뉴스 목록 조회 실패: HTTP ${news.status}`);
  }

  return {
    termIds: termContent.map((term) => Number(term.id)),
    newsIds: news.json('content').map((article) => Number(article.id)),
  };
}

export default function (data) {
  const termId = randomItem(data.termIds);
  const scenario = Math.random();

  if (scenario < 0.35) {
    const response = http.get(
      `${BASE_URL}/api/v1/terms?query=${SEARCH_QUERY}&page=0&size=20`,
      { tags: { endpoint: 'term-list' } },
    );
    check(response, {
      '용어 검색 성공': (result) => result.status === 200,
      '용어 검색 응답 유효': (result) => Array.isArray(result.json('content')),
    });
  } else if (scenario < 0.65) {
    const response = http.get(
      `${BASE_URL}/api/v1/terms/${termId}`,
      { tags: { endpoint: 'term-detail' } },
    );
    check(response, {
      '용어 상세 성공': (result) => result.status === 200,
      '용어 상세 ID 일치': (result) => Number(result.json('id')) === termId,
    });
  } else if (scenario < 0.82) {
    const response = http.get(
      `${BASE_URL}/api/v1/terms/${termId}/news?page=0&size=20`,
      { tags: { endpoint: 'related-news' } },
    );
    check(response, {
      '관련 뉴스 성공': (result) => result.status === 200,
      '관련 뉴스 응답 유효': (result) => Array.isArray(result.json('content')),
    });
  } else if (scenario < 0.94) {
    const response = http.get(
      `${BASE_URL}/api/v1/terms/popular?limit=20`,
      { tags: { endpoint: 'popular-terms' } },
    );
    check(response, {
      '인기 용어 성공': (result) => result.status === 200,
      '인기 용어 응답 유효': (result) => Array.isArray(result.json()),
    });
  } else if (data.newsIds.length > 0) {
    const newsId = randomItem(data.newsIds);
    const response = http.get(
      `${BASE_URL}/api/v1/news/${newsId}`,
      { tags: { endpoint: 'news-detail' } },
    );
    check(response, {
      '뉴스 상세 성공': (result) => result.status === 200,
      '뉴스 상세 ID 일치': (result) => Number(result.json('id')) === newsId,
    });
  }

  sleep(Math.random() * 0.8 + 0.2);
}

function randomItem(items) {
  return items[Math.floor(Math.random() * items.length)];
}
