import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { recentTerms, type RecentTerm } from '@/lib/recent-terms'

/** 이 브라우저에서 최근 본 용어. 기록이 없으면 섹션을 숨긴다. */
export function RecentTermsSection() {
  const [terms, setTerms] = useState<RecentTerm[]>(() => recentTerms.list())
  if (terms.length === 0) return null

  const handleClear = () => {
    recentTerms.clear()
    setTerms([])
  }

  return (
    <section aria-labelledby="recent-heading" className="mb-14">
      <div className="flex items-center justify-between">
        <h2 id="recent-heading" className="text-[22px] font-bold text-grey-900">
          최근 본 용어
        </h2>
        <Button variant="ghost" size="sm" onClick={handleClear}>
          기록 지우기
        </Button>
      </div>
      <ul className="mt-4 flex flex-wrap gap-2">
        {terms.map((term) => (
          <li key={term.id}>
            <Link
              to={`/terms/${term.id}`}
              className="inline-flex h-10 items-center rounded-control bg-card px-4 text-[15px] font-medium text-grey-800 transition-colors hover:bg-card-hover"
            >
              {term.name}
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}
