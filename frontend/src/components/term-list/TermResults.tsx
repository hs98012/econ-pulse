import { useQuery } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { ErrorState } from '@/components/ErrorState'
import { Pagination } from '@/components/Pagination'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import { errorMessage } from '@/lib/api/error-message'
import type { TermSummary } from '@/lib/api/types'
import { useSavedTerms } from './use-saved-terms'

/** 한 페이지에 보여 줄 용어 수 */
export const TERM_PAGE_SIZE = 20
const SKELETON_COUNT = 5

interface TermResultsProps {
  /** 비우면 전체 용어를 이름순으로 보여 준다. */
  query: string
  page: number
  onPageChange: (page: number) => void
  empty: ReactNode
}

/** 용어 목록(이름순)과 페이지 이동. 전체 용어·검색 결과 화면이 함께 쓴다. */
export function TermResults({ query, page, onPageChange, empty }: TermResultsProps) {
  const terms = useQuery({
    queryKey: ['terms', 'list', query, page, TERM_PAGE_SIZE],
    queryFn: () => termApi.search({ query: query || undefined, page, size: TERM_PAGE_SIZE }),
  })

  if (terms.isPending) {
    return (
      <div className="space-y-3">
        {Array.from({ length: SKELETON_COUNT }, (_, index) => (
          <Skeleton key={index} className="h-28 rounded-card" />
        ))}
      </div>
    )
  }
  if (terms.isError) return <ErrorState error={terms.error} onRetry={() => void terms.refetch()} />
  if (terms.data.content.length === 0) return empty

  const handlePageChange = (next: number) => {
    onPageChange(next)
    window.scrollTo({ top: 0 })
  }

  return (
    <>
      <p className="mb-3 text-sm text-grey-500 tabular-nums">
        총 {terms.data.totalElements.toLocaleString()}개
      </p>
      <ul className="space-y-3">
        {terms.data.content.map((term) => (
          <TermResultItem key={term.id} term={term} />
        ))}
      </ul>
      <Pagination page={page} totalPages={terms.data.totalPages} onChange={handlePageChange} />
    </>
  )
}

function TermResultItem({ term }: { term: TermSummary }) {
  return (
    <li className="relative">
      <Link
        to={`/terms/${term.id}`}
        className="block rounded-card bg-card p-6 pr-28 transition-colors hover:bg-card-hover"
      >
        <span className="flex flex-wrap items-center gap-2">
          <span className="text-lg font-semibold text-grey-900">{term.name}</span>
          {term.aliases.map((alias) => (
            <Badge key={alias}>{alias}</Badge>
          ))}
        </span>
        <span className="mt-2 line-clamp-2 text-[15px] text-grey-600">{term.definition}</span>
      </Link>
      <div className="absolute top-5 right-5">
        <SaveAction termId={term.id} />
      </div>
    </li>
  )
}

function SaveAction({ termId }: { termId: number }) {
  const { isLoggedIn, isReady, isSaved, save } = useSavedTerms()
  if (!isLoggedIn || !isReady) return null
  if (isSaved(termId)) return <Badge>저장됨</Badge>

  return (
    <div className="flex flex-col items-end gap-1">
      <Button variant="secondary" size="sm" disabled={save.isPending} onClick={() => save.mutate(termId)}>
        저장
      </Button>
      {save.isError && <p className="text-xs text-grey-700">{errorMessage(save.error)}</p>}
    </div>
  )
}
