import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'

interface PaginationProps {
  /** 0부터 시작하는 페이지 번호(백엔드와 동일) */
  page: number
  totalPages: number
  onChange: (page: number) => void
}

/** 현재 페이지 양옆으로 보여 줄 번호 수 */
const SIBLING_COUNT = 2

type PageItem = number | 'gap-start' | 'gap-end'

/** 첫 페이지, 현재 ± SIBLING_COUNT, 마지막 페이지를 보여 주고 사이는 말줄임으로 줄인다. */
function pageItems(page: number, totalPages: number): PageItem[] {
  const last = totalPages - 1
  const start = Math.max(1, page - SIBLING_COUNT)
  const end = Math.min(last - 1, page + SIBLING_COUNT)
  const middle = Array.from({ length: Math.max(0, end - start + 1) }, (_, index) => start + index)
  return [
    0,
    ...(start > 1 ? (['gap-start'] as const) : []),
    ...middle,
    ...(end < last - 1 ? (['gap-end'] as const) : []),
    ...(last > 0 ? [last] : []),
  ]
}

export function Pagination({ page, totalPages, onChange }: PaginationProps) {
  if (totalPages <= 1) return null
  return (
    <nav aria-label="페이지 이동" className="mt-8 flex flex-wrap items-center justify-center gap-1">
      <Button variant="ghost" size="sm" disabled={page <= 0} onClick={() => onChange(page - 1)}>
        이전
      </Button>
      {pageItems(page, totalPages).map((item) =>
        typeof item === 'number' ? (
          <Button
            key={item}
            variant="ghost"
            size="sm"
            aria-current={item === page ? 'page' : undefined}
            className={cn('min-w-9 px-2 tabular-nums', item === page && 'bg-grey-100 text-grey-900')}
            onClick={() => onChange(item)}
          >
            {item + 1}
          </Button>
        ) : (
          <span key={item} aria-hidden className="px-1 text-grey-500">
            …
          </span>
        ),
      )}
      <Button variant="ghost" size="sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        다음
      </Button>
    </nav>
  )
}
