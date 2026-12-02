import { useQuery } from '@tanstack/react-query'
import { useEffect } from 'react'
import { Link, useParams } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import { isApiError } from '@/lib/api/error-message'
import { recentTerms } from '@/lib/recent-terms'
import { BookmarkButton } from './BookmarkButton'
import { MemoSection } from './MemoSection'
import { RelatedNewsList } from './RelatedNewsList'
import { splitDefinition } from './split-definition'
import { useTermBookmark } from './use-term-bookmark'

function parseTermId(raw: string | undefined): number | null {
  const id = Number(raw)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

export function TermDetailPage() {
  const termId = parseTermId(useParams().termId)
  if (termId === null) return <TermNotFound />
  return <TermDetail termId={termId} />
}

function TermNotFound() {
  return (
    <EmptyState
      className="mt-8"
      title="용어를 찾을 수 없어요"
      description="삭제되었거나 주소가 잘못된 용어예요."
      action={
        <Button asChild variant="secondary">
          <Link to="/terms">다른 용어 찾기</Link>
        </Button>
      }
    />
  )
}

function TermDetail({ termId }: { termId: number }) {
  // 공개 상세 조회 성공은 인기 점수를 올린다. 캐시를 써서 같은 화면 재방문 시 중복 호출을 줄인다.
  const term = useQuery({ queryKey: ['terms', 'detail', termId], queryFn: () => termApi.detail(termId) })
  const bookmarkState = useTermBookmark(termId)
  const loadedName = term.data?.name
  const isNotFound = term.isError && isApiError(term.error, 'TERM_NOT_FOUND')

  useEffect(() => {
    if (loadedName) recentTerms.record({ id: termId, name: loadedName })
  }, [termId, loadedName])

  useEffect(() => {
    if (isNotFound) recentTerms.remove(termId)
  }, [termId, isNotFound])

  if (term.isPending) return <DetailSkeleton />
  if (term.isError) {
    if (isApiError(term.error, 'TERM_NOT_FOUND')) return <TermNotFound />
    return <ErrorState error={term.error} onRetry={() => void term.refetch()} />
  }

  const { lead, rest } = splitDefinition(term.data.definition)
  const savedBookmark = bookmarkState.bookmark.data ?? null

  return (
    <article>
      <header className="flex items-start justify-between gap-6">
        <div className="min-w-0">
          <h1 className="text-[32px] leading-tight font-bold text-grey-900">{term.data.name}</h1>
          {term.data.aliases.length > 0 && (
            <ul className="mt-3 flex flex-wrap gap-1.5" aria-label="별칭">
              {term.data.aliases.map((alias) => (
                <li key={alias}>
                  <Badge>{alias}</Badge>
                </li>
              ))}
            </ul>
          )}
        </div>
        <div className="shrink-0 pt-1">
          <BookmarkButton state={bookmarkState} />
        </div>
      </header>

      <p className="mt-8 max-w-[720px] rounded-card bg-grey-100 px-6 py-5 text-xl leading-relaxed font-semibold text-grey-900">
        {lead}
      </p>
      {rest && (
        <p className="mt-6 max-w-[720px] text-[17px] leading-8 whitespace-pre-line text-grey-800">{rest}</p>
      )}

      {savedBookmark && (
        <MemoSection key={savedBookmark.id} bookmark={savedBookmark} updateMemo={bookmarkState.updateMemo} />
      )}

      <section aria-labelledby="news-heading" className="mt-14">
        <h2 id="news-heading" className="mb-4 text-[22px] font-bold text-grey-900">
          관련 뉴스
        </h2>
        <RelatedNewsList termId={termId} />
      </section>
    </article>
  )
}

function DetailSkeleton() {
  return (
    <div className="space-y-6">
      <Skeleton className="h-10 w-56" />
      <Skeleton className="h-6 w-40" />
      <Skeleton className="h-24 max-w-[720px] rounded-card" />
      <Skeleton className="h-32 max-w-[720px]" />
    </div>
  )
}
