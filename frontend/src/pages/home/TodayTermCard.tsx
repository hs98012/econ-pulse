import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { Skeleton } from '@/components/ui/skeleton'
import { termApi } from '@/lib/api/endpoints'
import { splitDefinition } from '@/pages/term-detail/split-definition'

const MILLIS_PER_DAY = 86_400_000
/** 연속한 날짜가 이름순으로 붙은 용어를 고르지 않도록 흩뜨리는 소수 */
const SPREAD_PRIME = 7919

/** 사용자의 현지 날짜 기준 일련번호. 같은 날에는 같은 값이다. */
function localDayNumber(now: Date): number {
  return Math.floor(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) / MILLIS_PER_DAY)
}

/** 날마다 바뀌는 용어 하나. 전체 용어 수를 먼저 알고, 그 안에서 오늘의 순번을 고른다. */
export function TodayTermCard() {
  // 화면을 연 날짜로 고정한다(렌더마다 다시 계산하지 않는다).
  const [dayNumber] = useState(() => localDayNumber(new Date()))
  const count = useQuery({
    queryKey: ['terms', 'list', '', 0, 1],
    queryFn: () => termApi.search({ page: 0, size: 1 }),
  })
  const total = count.data?.totalElements ?? 0
  const index = total > 0 ? (dayNumber * SPREAD_PRIME) % total : null

  const today = useQuery({
    queryKey: ['terms', 'list', '', index, 1],
    queryFn: () => termApi.search({ page: index ?? 0, size: 1 }),
    enabled: index !== null,
  })

  // 용어가 없거나 불러오지 못하면 홈의 다른 내용을 가리지 않도록 조용히 숨긴다.
  if (count.isError || today.isError || (count.isSuccess && total === 0)) return null
  const term = today.data?.content[0]
  if (!term) return <Skeleton className="mb-14 h-40 rounded-card" />

  return (
    <section aria-labelledby="today-heading" className="mb-14">
      <Link
        to={`/terms/${term.id}`}
        className="block rounded-card bg-card p-7 transition-colors hover:bg-card-hover"
      >
        <span id="today-heading" className="text-sm font-semibold text-primary">
          오늘의 용어
        </span>
        <span className="mt-2 block text-2xl font-bold text-grey-900">{term.name}</span>
        <span className="mt-3 line-clamp-3 block text-[15px] leading-relaxed text-grey-700">
          {splitDefinition(term.definition).lead}
        </span>
        <span className="mt-4 block text-sm font-medium text-grey-500">자세히 보기</span>
      </Link>
    </section>
  )
}
