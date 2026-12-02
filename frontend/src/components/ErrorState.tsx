import { Button } from '@/components/ui/button'
import { errorMessage } from '@/lib/api/error-message'
import { EmptyState } from './EmptyState'

interface ErrorStateProps {
  error: unknown
  onRetry?: () => void
}

export function ErrorState({ error, onRetry }: ErrorStateProps) {
  return (
    <EmptyState
      title="불러오지 못했어요"
      description={errorMessage(error)}
      action={
        onRetry && (
          <Button variant="secondary" onClick={onRetry}>
            다시 시도
          </Button>
        )
      }
    />
  )
}
