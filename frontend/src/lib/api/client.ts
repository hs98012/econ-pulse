import { tokenStorage } from '@/lib/auth/token-storage'
import type { ErrorResponse } from './types'

const API_BASE = '/api/v1'
const NETWORK_ERROR_CODE = 'NETWORK_ERROR'
const UNKNOWN_ERROR_CODE = 'UNKNOWN_ERROR'

export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

interface AuthFailureHandlers {
  onUnauthorized: () => void
  onForbidden: () => void
}

let authFailureHandlers: AuthFailureHandlers | null = null

/** 401·403 공통 처리(로그인 이동, 권한 없음 안내)를 라우터 쪽에서 등록한다. */
export function setAuthFailureHandlers(handlers: AuthFailureHandlers) {
  authFailureHandlers = handlers
}

type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE'

interface RequestOptions {
  method?: HttpMethod
  body?: unknown
}

function isErrorResponse(value: unknown): value is ErrorResponse {
  return typeof value === 'object' && value !== null && 'code' in value && 'message' in value
}

async function toApiError(response: Response): Promise<ApiError> {
  const body: unknown = await response.json().catch(() => null)
  if (isErrorResponse(body)) {
    return new ApiError(response.status, body.code, body.message)
  }
  return new ApiError(response.status, UNKNOWN_ERROR_CODE, response.statusText)
}

function handleAuthFailure(error: ApiError) {
  // 로그인 실패(INVALID_CREDENTIALS)는 폼에서 보여주고, 인증 필요(UNAUTHORIZED)만 세션 만료로 본다.
  if (error.status === 401 && error.code === 'UNAUTHORIZED') {
    tokenStorage.clear()
    authFailureHandlers?.onUnauthorized()
  } else if (error.status === 403) {
    authFailureHandlers?.onForbidden()
  }
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  const token = tokenStorage.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'

  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    })
  } catch {
    throw new ApiError(0, NETWORK_ERROR_CODE, 'Network request failed.')
  }

  if (!response.ok) {
    const error = await toApiError(response)
    handleAuthFailure(error)
    throw error
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}
