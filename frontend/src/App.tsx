import { createBrowserRouter, Navigate, RouterProvider } from 'react-router'
import { AdminLayout } from '@/components/layout/AdminLayout'
import { UserLayout } from '@/components/layout/UserLayout'
import { RequireAuth } from '@/components/RequireAuth'
import { setAuthFailureHandlers } from '@/lib/api/client'
import { AdminTermsPage } from '@/pages/admin/AdminTermsPage'
import { BookmarksPage } from '@/pages/BookmarksPage'
import { ForbiddenPage } from '@/pages/ForbiddenPage'
import { HomePage } from '@/pages/HomePage'
import { LoginPage } from '@/pages/LoginPage'
import { NotFoundPage } from '@/pages/NotFoundPage'
import { SearchPage } from '@/pages/SearchPage'
import { SignupPage } from '@/pages/SignupPage'
import { TermsPage } from '@/pages/TermsPage'
import { TermDetailPage } from '@/pages/term-detail/TermDetailPage'

const router = createBrowserRouter([
  {
    element: <UserLayout />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'search', element: <SearchPage /> },
      { path: 'terms', element: <TermsPage /> },
      { path: 'terms/:termId', element: <TermDetailPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'signup', element: <SignupPage /> },
      { path: 'forbidden', element: <ForbiddenPage /> },
      {
        element: <RequireAuth />,
        children: [{ path: 'me/bookmarks', element: <BookmarksPage /> }],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
  {
    path: 'admin',
    element: <RequireAuth role="ADMIN" />,
    children: [
      {
        element: <AdminLayout />,
        children: [
          { index: true, element: <Navigate to="terms" replace /> },
          { path: 'terms', element: <AdminTermsPage /> },
        ],
      },
    ],
  },
])

// 401(세션 만료·인증 필요): 현재 경로를 기억하고 로그인으로. 403: 권한 없음 안내.
setAuthFailureHandlers({
  onUnauthorized: () => {
    const { pathname, search } = window.location
    if (pathname === '/login') return
    void router.navigate(`/login?redirect=${encodeURIComponent(pathname + search)}`, { replace: true })
  },
  onForbidden: () => {
    void router.navigate('/forbidden', { replace: true })
  },
})

export function App() {
  return <RouterProvider router={router} />
}
