import http from 'k6/http';
import { check, fail, sleep } from 'k6';

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');

export const options = {
  vus: 1,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
    checks: ['rate>0.99'],
  },
};

export function setup() {
  const terms = http.get(`${BASE_URL}/api/v1/terms?page=0&size=10`);
  if (terms.status !== 200) {
    fail(`용어 목록 조회 실패: HTTP ${terms.status}`);
  }

  const termContent = terms.json('content');
  if (!Array.isArray(termContent) || termContent.length === 0) {
    fail('부하 테스트 전에 샘플 데이터를 생성해야 합니다.');
  }

  const news = http.get(`${BASE_URL}/api/v1/news?page=0&size=10`);
  if (news.status !== 200) {
    fail(`뉴스 목록 조회 실패: HTTP ${news.status}`);
  }

  const newsContent = news.json('content');
  return {
    termId: Number(__ENV.TERM_ID || termContent[0].id),
    newsId: Array.isArray(newsContent) && newsContent.length > 0
      ? Number(__ENV.NEWS_ID || newsContent[0].id)
      : null,
  };
}

export default function (data) {
  const termList = http.get(
    `${BASE_URL}/api/v1/terms?query=${encodeURIComponent('부하테스트')}&page=0&size=20`,
    { tags: { endpoint: 'term-list' } },
  );
  check(termList, {
    '용어 검색 200': (response) => response.status === 200,
    '용어 검색 content 반환': (response) => Array.isArray(response.json('content')),
  });

  const termDetail = http.get(
    `${BASE_URL}/api/v1/terms/${data.termId}`,
    { tags: { endpoint: 'term-detail' } },
  );
  check(termDetail, {
    '용어 상세 200': (response) => response.status === 200,
    '용어 상세 ID 일치': (response) => Number(response.json('id')) === data.termId,
  });

  const relatedNews = http.get(
    `${BASE_URL}/api/v1/terms/${data.termId}/news?page=0&size=20`,
    { tags: { endpoint: 'related-news' } },
  );
  check(relatedNews, {
    '관련 뉴스 200': (response) => response.status === 200,
    '관련 뉴스 content 반환': (response) => Array.isArray(response.json('content')),
  });

  const popularTerms = http.get(
    `${BASE_URL}/api/v1/terms/popular?limit=10`,
    { tags: { endpoint: 'popular-terms' } },
  );
  check(popularTerms, {
    '인기 용어 200': (response) => response.status === 200,
    '인기 용어 배열 반환': (response) => Array.isArray(response.json()),
  });

  if (data.newsId !== null) {
    const newsDetail = http.get(
      `${BASE_URL}/api/v1/news/${data.newsId}`,
      { tags: { endpoint: 'news-detail' } },
    );
    check(newsDetail, {
      '뉴스 상세 200': (response) => response.status === 200,
      '뉴스 상세 ID 일치': (response) => Number(response.json('id')) === data.newsId,
    });
  }

  sleep(1);
}
