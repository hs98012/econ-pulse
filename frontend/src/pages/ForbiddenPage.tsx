import { Link } from 'react-router'
import { Button } from '@/components/ui/button'

export function ForbiddenPage() {
  return (
    <div className="mx-auto max-w-md py-16 text-center">
      <h1 className="text-[28px] font-bold text-grey-900">접근 권한이 없어요</h1>
      <p className="mt-3 text-grey-600">이 화면은 관리자만 사용할 수 있어요. 필요하면 관리자 계정으로 로그인해 주세요.</p>
      <Button asChild size="lg" className="mt-8">
        <Link to="/">홈으로</Link>
      </Button>
    </div>
  )
}
