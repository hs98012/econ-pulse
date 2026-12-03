import { apiRequest } from './client'
import type {
  Bookmark,
  BookmarkCreateRequest,
  BookmarkUpdateRequest,
  LoginRequest,
  LoginResponse,
  PageResponse,
  PopularTerm,
  SignupRequest,
  TermDetail,
  TermRelatedNews,
  TermSummary,
  TermWriteRequest,
  UserResponse,
} from './types'

/** 백엔드 페이지 size 상한(docs/03-api-spec.md 공통 규칙). */
export const MAX_PAGE_SIZE = 100

function query(params: Record<string, string | number | undefined>): string {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== '') search.set(key, String(value))
  })
  const text = search.toString()
  return text ? `?${text}` : ''
}

export const authApi = {
  signup: (body: SignupRequest) => apiRequest<UserResponse>('/auth/signup', { method: 'POST', body }),
  login: (body: LoginRequest) => apiRequest<LoginResponse>('/auth/login', { method: 'POST', body }),
  me: () => apiRequest<UserResponse>('/me'),
}

export const termApi = {
  search: (params: { query?: string; page?: number; size?: number }) =>
    apiRequest<PageResponse<TermSummary>>(`/terms${query(params)}`),
  /** 공개 상세 조회 성공은 오늘의 인기 점수를 1 올린다. 관리자 화면에서는 호출하지 않는다. */
  detail: (termId: number) => apiRequest<TermDetail>(`/terms/${termId}`),
  relatedNews: (termId: number, params: { page?: number; size?: number }) =>
    apiRequest<PageResponse<TermRelatedNews>>(`/terms/${termId}/news${query(params)}`),
  popular: (limit: number) => apiRequest<PopularTerm[]>(`/terms/popular${query({ limit })}`),
  create: (body: TermWriteRequest) => apiRequest<TermDetail>('/terms', { method: 'POST', body }),
  update: (termId: number, body: TermWriteRequest) =>
    apiRequest<TermDetail>(`/terms/${termId}`, { method: 'PUT', body }),
  remove: (termId: number) => apiRequest<void>(`/terms/${termId}`, { method: 'DELETE' }),
}

export const bookmarkApi = {
  list: (params: { page?: number; size?: number }) =>
    apiRequest<PageResponse<Bookmark>>(`/me/bookmarks${query(params)}`),
  create: (body: BookmarkCreateRequest) => apiRequest<Bookmark>('/me/bookmarks', { method: 'POST', body }),
  updateMemo: (bookmarkId: number, body: BookmarkUpdateRequest) =>
    apiRequest<Bookmark>(`/me/bookmarks/${bookmarkId}`, { method: 'PUT', body }),
  remove: (bookmarkId: number) => apiRequest<void>(`/me/bookmarks/${bookmarkId}`, { method: 'DELETE' }),

  /** 용어별 북마크 조회 API가 없어 목록을 최대 size로 넘기며 termId를 찾는다. */
  async findByTermId(termId: number): Promise<Bookmark | null> {
    for (let page = 0; ; page += 1) {
      const result = await bookmarkApi.list({ page, size: MAX_PAGE_SIZE })
      const found = result.content.find((bookmark) => bookmark.termId === termId)
      if (found) return found
      if (page + 1 >= result.totalPages) return null
    }
  },

  /** 목록 화면의 '저장됨' 표시용. 단어장 전체를 최대 size로 넘기며 모은다. */
  async listAll(): Promise<Bookmark[]> {
    const pages: Bookmark[][] = []
    for (let page = 0; ; page += 1) {
      const result = await bookmarkApi.list({ page, size: MAX_PAGE_SIZE })
      pages.push(result.content)
      if (page + 1 >= result.totalPages) return pages.flat()
    }
  },
}
