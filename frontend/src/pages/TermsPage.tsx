import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { TermResults } from '@/components/term-list/TermResults'
import { TermSearchForm } from '@/components/term-list/TermSearchForm'
import { Button } from '@/components/ui/button'
import { useListParams } from '@/lib/use-page-param'

/** 등록된 모든 용어를 이름순으로 넘겨 보는 화면. */
export function TermsPage() {
  const { page, setPage } = useListParams()

  return (
    <div>
      <h1 className="text-[28px] font-bold text-grey-900">전체 용어</h1>
      <p className="mt-1 text-grey-500">모든 경제 용어를 이름순으로 볼 수 있어요.</p>
      <TermSearchForm />
      <div className="mt-8">
        <TermResults
          query=""
          page={page}
          onPageChange={setPage}
          empty={
            <EmptyState
              title="등록된 용어가 아직 없어요"
              action={
                <Button asChild variant="secondary">
                  <Link to="/">홈으로</Link>
                </Button>
              }
            />
          }
        />
      </div>
    </div>
  )
}
