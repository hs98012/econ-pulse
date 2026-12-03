import { Link, Navigate } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { TermResults } from '@/components/term-list/TermResults'
import { TermSearchForm } from '@/components/term-list/TermSearchForm'
import { Button } from '@/components/ui/button'
import { useListParams } from '@/lib/use-page-param'

export function SearchPage() {
  const { page, q, setPage } = useListParams()
  // 검색어 없는 검색은 전체 용어 화면과 같다.
  if (!q) return <Navigate to="/terms" replace />

  return (
    <div>
      <h1 className="text-[28px] font-bold text-grey-900">‘{q}’ 검색 결과</h1>
      <TermSearchForm key={q} initialQuery={q} />
      <div className="mt-8">
        <TermResults
          query={q}
          page={page}
          onPageChange={setPage}
          empty={
            <EmptyState
              title={`‘${q}’와 일치하는 용어가 없어요`}
              description="다른 이름이나 별칭으로 찾아보세요."
              action={
                <Button asChild variant="secondary">
                  <Link to="/terms">전체 용어 보기</Link>
                </Button>
              }
            />
          }
        />
      </div>
    </div>
  )
}
