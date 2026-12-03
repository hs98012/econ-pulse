import type { ComponentProps } from 'react'
import { cn } from '@/lib/utils'

export function Textarea({ className, ...props }: ComponentProps<'textarea'>) {
  return (
    <textarea
      className={cn(
        'min-h-28 w-full resize-y rounded-control bg-input px-4 py-3 text-base leading-relaxed text-foreground placeholder:text-grey-500',
        'outline-none focus-visible:outline-2 focus-visible:outline-ring focus-visible:outline-offset-0 focus-visible:bg-background',
        className,
      )}
      {...props}
    />
  )
}
