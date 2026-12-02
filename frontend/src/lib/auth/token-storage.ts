/**
 * access token 저장소. 이유와 XSS 트레이드오프는 frontend/README.md를 참고한다.
 * 만료 시각을 함께 저장해 만료된 token은 보내지 않는다(만료 token은 공개 API에서도 401이 된다).
 */

const STORAGE_KEY = 'econpulse.auth'
const MILLIS_PER_SECOND = 1000

interface StoredToken {
  accessToken: string
  expiresAt: number
}

type Listener = () => void

const listeners = new Set<Listener>()

function emit() {
  listeners.forEach((listener) => listener())
}

function isStoredToken(value: unknown): value is StoredToken {
  if (typeof value !== 'object' || value === null) return false
  const candidate = value as Record<string, unknown>
  return typeof candidate.accessToken === 'string' && typeof candidate.expiresAt === 'number'
}

function read(): StoredToken | null {
  const raw = window.localStorage.getItem(STORAGE_KEY)
  if (!raw) return null
  try {
    const parsed: unknown = JSON.parse(raw)
    return isStoredToken(parsed) ? parsed : null
  } catch {
    return null
  }
}

window.addEventListener('storage', (event) => {
  if (event.key === STORAGE_KEY) emit()
})

export const tokenStorage = {
  /** 유효한 token만 반환한다. 만료됐거나 손상된 값은 지운다. */
  get(): string | null {
    const stored = read()
    if (!stored || Date.now() >= stored.expiresAt) {
      if (window.localStorage.getItem(STORAGE_KEY) !== null) {
        window.localStorage.removeItem(STORAGE_KEY)
      }
      return null
    }
    return stored.accessToken
  },

  save(accessToken: string, expiresInSeconds: number) {
    const value: StoredToken = {
      accessToken,
      expiresAt: Date.now() + expiresInSeconds * MILLIS_PER_SECOND,
    }
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(value))
    emit()
  },

  clear() {
    window.localStorage.removeItem(STORAGE_KEY)
    emit()
  },

  subscribe(listener: Listener): () => void {
    listeners.add(listener)
    return () => listeners.delete(listener)
  },
}
