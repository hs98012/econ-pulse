import { Link, NavLink, Outlet, useNavigate } from 'react-router'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/lib/auth/use-auth'
import { cn } from '@/lib/utils'

const NAV_ITEMS = [{ to: '/admin/terms', label: '용어 관리' }] as const

export function AdminLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  const handleLogout = () => {
    logout()
    navigate('/')
  }

  return (
    <div className="min-h-svh bg-background">
      <aside className="fixed inset-y-0 left-0 flex w-60 flex-col bg-section px-3 py-5">
        <Link to="/admin" className="px-3 text-lg font-bold text-grey-900">
          EconPulse <span className="text-sm font-semibold text-grey-500">관리자</span>
        </Link>
        <nav className="mt-8 flex flex-col gap-1" aria-label="관리자 메뉴">
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) =>
                cn(
                  'rounded-control px-3 py-2.5 text-[15px] font-medium',
                  isActive ? 'bg-primary-soft text-primary' : 'text-grey-700 hover:bg-grey-100',
                )
              }
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <Link to="/" className="mt-auto px-3 text-sm text-grey-500 hover:text-grey-700">
          사용자 화면으로
        </Link>
      </aside>

      <div className="pl-60">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-end gap-2 bg-background px-8">
          <span className="text-sm text-grey-700">{user?.nickname}님</span>
          <Button variant="ghost" size="sm" onClick={handleLogout}>
            로그아웃
          </Button>
        </header>
        <main className="px-8 pt-4 pb-16">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
