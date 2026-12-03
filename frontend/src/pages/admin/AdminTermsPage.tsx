import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { ErrorState } from '@/components/ErrorState'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { termApi } from '@/lib/api/endpoints'
import type { TermSummary } from '@/lib/api/types'
import { useListParams } from '@/lib/use-page-param'
import { DeleteTermDialog } from './DeleteTermDialog'
import { TermFormSheet } from './TermFormSheet'

const PAGE_SIZE = 20
const SKELETON_ROWS = 8
const COLUMN_COUNT = 4

type SheetState = { open: false } | { open: true; term: TermSummary | null }

export function AdminTermsPage() {
  const { page, q, setPage, setQuery } = useListParams()
  const [keyword, setKeyword] = useState(q)
  const [sheet, setSheet] = useState<SheetState>({ open: false })
  const [deleting, setDeleting] = useState<TermSummary | null>(null)
  const terms = useQuery({
    queryKey: ['terms', 'list', q, page, PAGE_SIZE],
    queryFn: () => termApi.search({ query: q || undefined, page, size: PAGE_SIZE }),
  })

  const handleSearch = (event: FormEvent) => {
    event.preventDefault()
    setQuery(keyword.trim())
  }

  return (
    <div>
      <div className="flex items-end justify-between gap-4">
        <div>
          <h1 className="text-[28px] font-bold text-grey-900">용어 관리</h1>
          <p className="mt-1 text-sm text-grey-500">
            ACTIVE 용어만 보여요{terms.data ? ` · 총 ${terms.data.totalElements}개` : ''}
          </p>
        </div>
      </div>

      <div className="mt-6 flex items-center justify-between gap-3">
        <form role="search" onSubmit={handleSearch} className="flex w-full max-w-md gap-2">
          <Input
            aria-label="용어명·별칭 검색"
            placeholder="용어명·별칭 검색"
            className="h-10 text-[15px]"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
          />
          <Button type="submit" variant="secondary" className="h-10">
            검색
          </Button>
        </form>
        <Button className="h-10" onClick={() => setSheet({ open: true, term: null })}>
          용어 등록
        </Button>
      </div>

      <div className="mt-5 overflow-hidden rounded-card bg-background ring-1 ring-grey-100">
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead className="w-20">ID</TableHead>
              <TableHead className="w-56">용어명</TableHead>
              <TableHead>별칭</TableHead>
              <TableHead className="w-32 text-right">액션</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {terms.isPending ? (
              Array.from({ length: SKELETON_ROWS }, (_, index) => (
                <TableRow key={index}>
                  <TableCell colSpan={COLUMN_COUNT}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : terms.isError ? (
              <TableRow>
                <TableCell colSpan={COLUMN_COUNT}>
                  <ErrorState error={terms.error} onRetry={() => void terms.refetch()} />
                </TableCell>
              </TableRow>
            ) : terms.data.content.length === 0 ? (
              <TableRow>
                <TableCell colSpan={COLUMN_COUNT} className="py-12 text-center">
                  <p className="font-semibold text-grey-800">{q ? `‘${q}’와 일치하는 용어가 없어요` : '등록된 용어가 없어요'}</p>
                  {q ? (
                    <Button variant="ghost" size="sm" className="mt-3" onClick={() => { setKeyword(''); setQuery('') }}>
                      검색 초기화
                    </Button>
                  ) : (
                    <p className="mt-1 text-sm text-grey-500">오른쪽 위 ‘용어 등록’으로 첫 용어를 추가해 보세요.</p>
                  )}
                </TableCell>
              </TableRow>
            ) : (
              terms.data.content.map((term) => (
                <TableRow key={term.id}>
                  <TableCell className="text-grey-500 tabular-nums">{term.id}</TableCell>
                  <TableCell className="font-semibold text-grey-900">{term.name}</TableCell>
                  <TableCell className="text-grey-600">{term.aliases.length > 0 ? term.aliases.join(', ') : '—'}</TableCell>
                  <TableCell className="text-right whitespace-nowrap">
                    <Button variant="ghost" size="sm" onClick={() => setSheet({ open: true, term })}>
                      수정
                    </Button>
                    <Button variant="ghost" size="sm" onClick={() => setDeleting(term)}>
                      삭제
                    </Button>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>

      {terms.data && <Pagination page={page} totalPages={terms.data.totalPages} onChange={setPage} />}

      <TermFormSheet
        open={sheet.open}
        term={sheet.open ? sheet.term : null}
        onOpenChange={(open) => !open && setSheet({ open: false })}
      />
      <DeleteTermDialog term={deleting} onClose={() => setDeleting(null)} />
    </div>
  )
}
