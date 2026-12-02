import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './App'
import { ApiError } from './lib/api/client'
import { AuthProvider } from './lib/auth/AuthProvider'
import './index.css'

const MAX_RETRIES = 2
const STALE_TIME_MS = 30_000

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // 4xx는 다시 시도해도 결과가 같으므로 재시도하지 않는다.
      retry: (failureCount, error) =>
        !(error instanceof ApiError && error.status >= 400 && error.status < 500) && failureCount < MAX_RETRIES,
      // 상세 조회는 인기 점수를 올리므로 창 포커스마다 다시 부르지 않는다.
      refetchOnWindowFocus: false,
      staleTime: STALE_TIME_MS,
    },
  },
})

const rootElement = document.getElementById('root')
if (!rootElement) throw new Error('Root element #root was not found.')

createRoot(rootElement).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </QueryClientProvider>
  </StrictMode>,
)
