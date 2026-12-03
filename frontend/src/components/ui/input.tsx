import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

/** 테두리 없이 옅은 회색 배경으로 구분하는 입력창. */
export function Input({ className, ...props }: ComponentProps<'input'>) {
  return (
    <input
      className={cn(
        'h-12 w-full rounded-control bg-input px-4 text-base text-foreground placeholder:text-grey-500',
        'outline-none focus-visible:outline-2 focus-visible:outline-ring focus-visible:outline-offset-0 focus-visible:bg-background',
        'aria-invalid:outline-2 aria-invalid:outline-grey-900',
        className,
      )}
      {...props}
    />
  )
}
