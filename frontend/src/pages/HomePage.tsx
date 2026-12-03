import { useQuery, type UseQueryResult } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import type { PopularTerm } from '@/lib/api/types'
import { RecentTermsSection } from './home/RecentTermsSection'
import { TodayTermCard } from './home/TodayTermCard'

const POPULAR_LIMIT = 10
const SKELETON_COUNT = 5

export function HomePage() {
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const popular = useQuery({
    queryKey: ['popular', POPULAR_LIMIT],
    queryFn: () => termApi.popular(POPULAR_LIMIT),
  })

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    const trimmed = keyword.trim()
    navigate(trimmed ? `/search?q=${encodeURIComponent(trimmed)}` : '/terms')
  }

  return (
    <div>
      <section className="pt-8 pb-14">
        <h1 className="text-[32px] leading-tight font-bold text-grey-900">경제 용어, 오늘 뉴스와 함께 이해해요</h1>
        <p className="mt-3 text-grey-600">용어 이름이나 별칭으로 찾아보세요.</p>
        <form role="search" onSubmit={handleSubmit} className="mt-8 flex gap-2">
          <Input
            aria-label="용어 검색"
            placeholder="예: 기준금리, 환율, 인플레이션"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            className="h-16 rounded-card px-6 text-lg"
          />
          <Button type="submit" size="lg" className="h-16 rounded-card px-8">
            검색
          </Button>
        </form>
      </section>

      <TodayTermCard />
      <RecentTermsSection />

      <section aria-labelledby="popular-heading">
        <h2 id="popular-heading" className="text-[22px] font-bold text-grey-900">
          오늘의 인기 용어
        </h2>
        <p className="mt-1 text-sm text-grey-500">오늘(UTC) 상세 조회가 많은 순서예요.</p>
        <div className="mt-5">
          <PopularList query={popular} />
        </div>
      </section>
    </div>
  )
}

function PopularList({ query }: { query: UseQueryResult<PopularTerm[]> }) {
  if (query.isPending) {
    return (
      <div className="space-y-3">
        {Array.from({ length: SKELETON_COUNT }, (_, index) => (
          <Skeleton key={index} className="h-20 rounded-card" />
        ))}
      </div>
    )
  }
  if (query.isError) {
    return <ErrorState error={query.error} onRetry={() => void query.refetch()} />
  }
  if (query.data.length === 0) {
    return (
      <EmptyState
        title="아직 오늘 조회된 용어가 없어요"
        description="첫 번째로 용어를 찾아보세요."
        action={
          <Button asChild variant="secondary">
            <Link to="/terms">전체 용어 보기</Link>
          </Button>
        }
      />
    )
  }
  return (
    <ol className="space-y-3">
      {query.data.map((term) => (
        <li key={term.economicTermId}>
          <Link
            to={`/terms/${term.economicTermId}`}
            className="flex items-center gap-5 rounded-card bg-card px-6 py-5 transition-colors hover:bg-card-hover"
          >
            <span className="w-6 text-lg font-bold text-grey-500 tabular-nums">{term.rank}</span>
            <span className="min-w-0 flex-1">
              <span className="block text-[17px] font-semibold text-grey-900">{term.name}</span>
              <span className="mt-0.5 block truncate text-[15px] text-grey-600">{term.description}</span>
            </span>
            <span className="shrink-0 text-sm text-grey-500 tabular-nums">조회 {term.score}</span>
          </Link>
        </li>
      ))}
    </ol>
  )
}
