/**
 * docs/03-api-spec.md의 응답 계약을 그대로 옮긴 타입.
 * 문서에 없는 필드는 추가하지 않는다. 시간 값은 UTC ISO 8601 문자열이다.
 */

export interface ErrorResponse {
  code: string
  message: string
  timestamp: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export type UserRole = 'USER' | 'ADMIN'

export interface UserResponse {
  id: number
  email: string
  nickname: string
  role: UserRole
  createdAt: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: 'Bearer'
  /** 초 단위 */
  expiresIn: number
  user: UserResponse
}

export interface SignupRequest {
  email: string
  password: string
  nickname: string
}

export interface LoginRequest {
  email: string
  password: string
}

/** GET /api/v1/terms 목록 항목. 생성·수정일은 포함되지 않는다. */
export interface TermSummary {
  id: number
  name: string
  definition: string
  aliases: string[]
}

export interface TermDetail {
  id: number
  name: string
  definition: string
  aliases: string[]
  latestNewsCount: number
  createdAt: string
  updatedAt: string
}

export interface TermWriteRequest {
  name: string
  definition: string
  aliases: string[]
}

export interface PopularTerm {
  rank: number
  economicTermId: number
  name: string
  description: string
  score: number
}

export type MatchType = 'EXACT_NAME' | 'ALIAS'

export interface TermRelatedNews {
  id: number
  title: string
  summary: string | null
  sourceName: string
  sourceUrl: string
  publishedAt: string
  matchType: MatchType
  confidenceScore: number
  matchedAt: string
}

export interface Bookmark {
  id: number
  termId: number
  termName: string
  termDefinition: string
  termActive: boolean
  memo: string | null
  createdAt: string
  updatedAt: string
}

export interface BookmarkCreateRequest {
  termId: number
  memo?: string | null
}

export interface BookmarkUpdateRequest {
  memo: string | null
}
