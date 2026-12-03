import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

interface EmptyStateProps {
  title: string
  description?: string
  action?: ReactNode
  className?: string
}

/** 빈 목록 안내. 항상 다음 행동(action)을 함께 둔다. */
export function EmptyState({ title, description, action, className }: EmptyStateProps) {
  return (
    <div className={cn('rounded-card bg-section px-6 py-12 text-center', className)}>
      <p className="text-lg font-semibold text-grey-800">{title}</p>
      {description && <p className="mt-1 text-[15px] text-grey-600">{description}</p>}
      {action && <div className="mt-6 flex justify-center">{action}</div>}
    </div>
  )
}
