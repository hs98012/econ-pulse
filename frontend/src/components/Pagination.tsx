import { Button } from '@/components/ui/button'

interface PaginationProps {
  /** 0부터 시작하는 페이지 번호(백엔드와 동일) */
  page: number
  totalPages: number
  onChange: (page: number) => void
}

export function Pagination({ page, totalPages, onChange }: PaginationProps) {
  if (totalPages <= 1) return null
  return (
    <nav aria-label="페이지 이동" className="mt-8 flex items-center justify-center gap-2">
      <Button variant="ghost" size="sm" disabled={page <= 0} onClick={() => onChange(page - 1)}>
        이전
      </Button>
      <span className="min-w-16 text-center text-sm text-grey-600">
        {page + 1} / {totalPages}
      </span>
      <Button variant="ghost" size="sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>
        다음
      </Button>
    </nav>
  )
}
