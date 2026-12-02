import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Pagination } from '@/components/Pagination'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import type { TermRelatedNews } from '@/lib/api/types'
import { formatDate, safeExternalUrl } from '@/lib/utils'

const NEWS_PAGE_SIZE = 10
const SKELETON_COUNT = 3

export function RelatedNewsList({ termId }: { termId: number }) {
  const [page, setPage] = useState(0)
  const news = useQuery({
    queryKey: ['terms', 'news', termId, page, NEWS_PAGE_SIZE],
    queryFn: () => termApi.relatedNews(termId, { page, size: NEWS_PAGE_SIZE }),
  })

  if (news.isPending) {
    return (
      <div className="space-y-3">
        {Array.from({ length: SKELETON_COUNT }, (_, index) => (
          <Skeleton key={index} className="h-24 rounded-card" />
        ))}
      </div>
    )
  }
  if (news.isError) {
    return <ErrorState error={news.error} onRetry={() => void news.refetch()} />
  }
  if (news.data.content.length === 0) {
    return (
      <EmptyState
        title="아직 연결된 뉴스가 없어요"
        description="뉴스가 수집되면 여기에 보여 드릴게요."
        action={
          <Button asChild variant="secondary">
            <Link to="/search">다른 용어 둘러보기</Link>
          </Button>
        }
      />
    )
  }
  return (
    <>
      <ul className="space-y-3">
        {news.data.content.map((item) => (
          <li key={item.id}>
            <NewsCard item={item} />
          </li>
        ))}
      </ul>
      <Pagination page={page} totalPages={news.data.totalPages} onChange={setPage} />
    </>
  )
}

function NewsCard({ item }: { item: TermRelatedNews }) {
  const href = safeExternalUrl(item.sourceUrl)
  const body = (
    <>
      <span className="line-clamp-2 text-[17px] font-semibold text-grey-900">{item.title}</span>
      <span className="mt-2 block text-sm text-grey-500">
        {item.sourceName} · {formatDate(item.publishedAt)}
      </span>
    </>
  )
  const className = 'block rounded-card bg-card p-5 transition-colors'
  if (!href) return <div className={className}>{body}</div>
  return (
    <a href={href} target="_blank" rel="noopener noreferrer" className={`${className} hover:bg-card-hover`}>
      {body}
      <span className="sr-only">(새 탭에서 열림)</span>
    </a>
  )
}
