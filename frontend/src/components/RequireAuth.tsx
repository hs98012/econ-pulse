import { Navigate, Outlet, useLocation } from 'react-router'
import { Skeleton } from '@/components/ui/skeleton'
import type { UserRole } from '@/lib/api/types'
import { useAuth } from '@/lib/auth/use-auth'

interface RequireAuthProps {
  role?: UserRole
}

/** 로그인이 필요하면 원래 경로를 redirect로 넘겨 로그인 페이지로, 역할이 다르면 권한 없음 페이지로 보낸다. */
export function RequireAuth({ role }: RequireAuthProps) {
  const { status, user } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return (
      <div className="mx-auto max-w-5xl space-y-4 px-5 py-10">
        <Skeleton className="h-9 w-48" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-24 w-full" />
      </div>
    )
  }
  if (!user) {
    const redirect = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?redirect=${redirect}`} replace />
  }
  if (role && user.role !== role) {
    return <Navigate to="/forbidden" replace />
  }
  return <Outlet />
}
