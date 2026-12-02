import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Pagination } from '@/components/Pagination'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import { useListParams } from '@/lib/use-page-param'

const PAGE_SIZE = 20
const SKELETON_COUNT = 5

export function SearchPage() {
  const { page, q, setPage, setQuery } = useListParams()
  const [keyword, setKeyword] = useState(q)
  const terms = useQuery({
    queryKey: ['terms', 'list', q, page, PAGE_SIZE],
    queryFn: () => termApi.search({ query: q || undefined, page, size: PAGE_SIZE }),
  })

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    setQuery(keyword.trim())
  }

  return (
    <div>
      <h1 className="text-[28px] font-bold text-grey-900">{q ? `‘${q}’ 검색 결과` : '전체 용어'}</h1>
      {terms.data && <p className="mt-1 text-grey-500">{terms.data.totalElements}개</p>}

      <form role="search" onSubmit={handleSubmit} className="mt-6 flex gap-2">
        <Input
          aria-label="용어 검색"
          placeholder="용어 이름이나 별칭"
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
        />
        <Button type="submit" className="h-12 px-6">
          검색
        </Button>
      </form>

      <div className="mt-8">
        {terms.isPending ? (
          <div className="space-y-3">
            {Array.from({ length: SKELETON_COUNT }, (_, index) => (
              <Skeleton key={index} className="h-28 rounded-card" />
            ))}
          </div>
        ) : terms.isError ? (
          <ErrorState error={terms.error} onRetry={() => void terms.refetch()} />
        ) : terms.data.content.length === 0 ? (
          <EmptyState
            title={q ? `‘${q}’와 일치하는 용어가 없어요` : '등록된 용어가 아직 없어요'}
            description={q ? '다른 이름이나 별칭으로 찾아보세요.' : undefined}
            action={
              q ? (
                <Button variant="secondary" onClick={() => { setKeyword(''); setQuery('') }}>
                  전체 용어 보기
                </Button>
              ) : (
                <Button asChild variant="secondary">
                  <Link to="/">홈으로</Link>
                </Button>
              )
            }
          />
        ) : (
          <>
            <ul className="space-y-3">
              {terms.data.content.map((term) => (
                <li key={term.id}>
                  <Link
                    to={`/terms/${term.id}`}
                    className="block rounded-card bg-card p-6 transition-colors hover:bg-card-hover"
                  >
                    <span className="flex flex-wrap items-center gap-2">
                      <span className="text-lg font-semibold text-grey-900">{term.name}</span>
                      {term.aliases.map((alias) => (
                        <Badge key={alias}>{alias}</Badge>
                      ))}
                    </span>
                    <span className="mt-2 line-clamp-2 text-[15px] text-grey-600">{term.definition}</span>
                  </Link>
                </li>
              ))}
            </ul>
            <Pagination page={page} totalPages={terms.data.totalPages} onChange={setPage} />
          </>
        )}
      </div>
    </div>
  )
}
