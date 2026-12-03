import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

/** 별칭·상태 표시용 작은 회색 태그. */
export function Badge({ className, ...props }: ComponentProps<'span'>) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-md bg-grey-100 px-2 py-0.5 text-[13px] font-medium text-grey-600',
        className,
      )}
      {...props}
    />
  )
}
