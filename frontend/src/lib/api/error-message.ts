import { ApiError } from './client'

const MESSAGES: Record<string, string> = {
  NETWORK_ERROR: '서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.',
  INVALID_CREDENTIALS: '이메일 또는 비밀번호가 맞지 않아요.',
  DUPLICATE_EMAIL: '이미 가입된 이메일이에요.',
  UNAUTHORIZED: '로그인이 필요해요.',
  FORBIDDEN: '이 기능을 사용할 권한이 없어요.',
  TERM_NOT_FOUND: '용어를 찾을 수 없어요.',
  BOOKMARK_NOT_FOUND: '단어장에서 찾을 수 없는 항목이에요.',
  DUPLICATE_BOOKMARK: '이미 단어장에 있는 용어예요.',
  DUPLICATE_TERM_NAME: '같은 이름의 용어가 이미 있어요. 삭제된 용어의 이름도 다시 쓸 수 없어요.',
  DUPLICATE_TERM_ALIAS: '다른 용어가 이미 쓰는 별칭이 있어요. 삭제된 용어의 별칭도 다시 쓸 수 없어요.',
  POPULAR_TERM_STORE_UNAVAILABLE: '인기 용어를 잠시 불러올 수 없어요.',
}

const FALLBACK_MESSAGE = '문제가 생겼어요. 잠시 후 다시 시도해 주세요.'

export function errorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) return FALLBACK_MESSAGE
  if (error.code === 'INVALID_REQUEST') return `입력값을 확인해 주세요. (${error.message})`
  return MESSAGES[error.code] ?? FALLBACK_MESSAGE
}

export function isApiError(error: unknown, code: string): boolean {
  return error instanceof ApiError && error.code === code
}
