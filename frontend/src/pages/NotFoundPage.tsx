import { Link } from 'react-router'
import { Button } from '@/components/ui/button'

export function NotFoundPage() {
  return (
    <div className="mx-auto max-w-md py-16 text-center">
      <h1 className="text-[28px] font-bold text-grey-900">페이지를 찾을 수 없어요</h1>
      <p className="mt-3 text-grey-600">주소가 바뀌었거나 없는 페이지예요.</p>
      <Button asChild size="lg" className="mt-8">
        <Link to="/">홈으로</Link>
      </Button>
    </div>
  )
}
