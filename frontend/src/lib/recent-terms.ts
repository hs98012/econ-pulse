/**
 * 최근 본 용어. 이 브라우저의 localStorage에만 남는다(계정과 무관, 서버로 보내지 않음).
 * 용어 id와 이름만 저장하며, 읽을 때 형식이 어긋난 값은 버린다.
 */

const STORAGE_KEY = 'econpulse.recentTerms'
export const RECENT_TERMS_LIMIT = 8

export interface RecentTerm {
  id: number
  name: string
}

function isRecentTerm(value: unknown): value is RecentTerm {
  if (typeof value !== 'object' || value === null) return false
  const candidate = value as Record<string, unknown>
  return Number.isSafeInteger(candidate.id) && typeof candidate.name === 'string'
}

function write(terms: RecentTerm[]) {
  window.localStorage.setItem(STORAGE_KEY, JSON.stringify(terms))
}

export const recentTerms = {
  list(): RecentTerm[] {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return []
    try {
      const parsed: unknown = JSON.parse(raw)
      return Array.isArray(parsed) ? parsed.filter(isRecentTerm).slice(0, RECENT_TERMS_LIMIT) : []
    } catch {
      return []
    }
  },

  /** 맨 앞에 추가하고 같은 용어의 이전 기록은 지운다. */
  record(term: RecentTerm) {
    const others = recentTerms.list().filter((item) => item.id !== term.id)
    write([{ id: term.id, name: term.name }, ...others].slice(0, RECENT_TERMS_LIMIT))
  },

  /** 삭제된 용어처럼 더 이상 열 수 없는 기록을 지운다. */
  remove(termId: number) {
    write(recentTerms.list().filter((item) => item.id !== termId))
  },

  clear() {
    window.localStorage.removeItem(STORAGE_KEY)
  },
}
