import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useSyncExternalStore, type ReactNode } from 'react'
import { ApiError } from '@/lib/api/client'
import { authApi } from '@/lib/api/endpoints'
import type { LoginRequest } from '@/lib/api/types'
import { AuthContext, ME_QUERY_KEY, type AuthContextValue } from './auth-context'
import { tokenStorage } from './token-storage'

const USER_SCOPED_QUERY_KEYS = [ME_QUERY_KEY, ['bookmarks']] as const

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const token = useSyncExternalStore(tokenStorage.subscribe, tokenStorage.get)

  const meQuery = useQuery({
    queryKey: ME_QUERY_KEY,
    queryFn: authApi.me,
    enabled: token !== null,
    retry: false,
  })

  // 로그아웃·만료 시 다른 사용자의 데이터가 캐시에 남지 않게 지운다.
  useEffect(() => {
    if (token === null) {
      USER_SCOPED_QUERY_KEYS.forEach((queryKey) => queryClient.removeQueries({ queryKey }))
    }
  }, [token, queryClient])

  // token의 사용자가 더 이상 없으면(404 USER_NOT_FOUND) 로그인 상태를 정리한다.
  useEffect(() => {
    if (meQuery.error instanceof ApiError && meQuery.error.code === 'USER_NOT_FOUND') {
      tokenStorage.clear()
    }
  }, [meQuery.error])

  const login = useCallback(
    async (request: LoginRequest) => {
      const response = await authApi.login(request)
      queryClient.setQueryData(ME_QUERY_KEY, response.user)
      tokenStorage.save(response.accessToken, response.expiresIn)
      return response.user
    },
    [queryClient],
  )

  const logout = useCallback(() => tokenStorage.clear(), [])

  const value = useMemo<AuthContextValue>(() => {
    const user = token !== null ? (meQuery.data ?? null) : null
    const status = token !== null && meQuery.isPending ? 'loading' : user ? 'authenticated' : 'anonymous'
    return { status, user, login, logout }
  }, [token, meQuery.data, meQuery.isPending, login, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
