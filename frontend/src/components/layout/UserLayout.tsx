import { Link, Outlet, useNavigate } from 'react-router'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/lib/auth/use-auth'

export function UserLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const handleLogout = () => {
    logout()
    navigate('/')
  }

  return (
    <div className="min-h-svh bg-background">
      <header className="sticky top-0 z-40 bg-background/95 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-5xl items-center justify-between px-5">
          <Link to="/" className="text-xl font-bold tracking-tight text-grey-900">
            EconPulse
          </Link>
          <nav className="flex items-center gap-1">
            {user?.role === 'ADMIN' && (
              <Button asChild variant="ghost" size="sm">
                <Link to="/admin">관리자</Link>
              </Button>
            )}
            <Button asChild variant="ghost" size="sm">
              <Link to="/terms">전체 용어</Link>
            </Button>
            <Button asChild variant="ghost" size="sm">
              <Link to="/me/bookmarks">내 단어장</Link>
            </Button>
            {user ? (
              <>
                <span className="hidden px-2 text-sm text-grey-600 sm:inline">{user.nickname}님</span>
                <Button variant="ghost" size="sm" onClick={handleLogout}>
                  로그아웃
                </Button>
              </>
            ) : (
              <Button asChild variant="ghost" size="sm">
                <Link to="/login">로그인</Link>
              </Button>
            )}
          </nav>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-5 pt-8 pb-24">
        <Outlet />
      </main>
    </div>
  )
}
