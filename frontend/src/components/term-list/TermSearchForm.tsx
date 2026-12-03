import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'

/** 검색어가 있으면 검색 결과로, 비어 있으면 전체 용어로 이동한다. */
export function TermSearchForm({ initialQuery = '' }: { initialQuery?: string }) {
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState(initialQuery)

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    const trimmed = keyword.trim()
    navigate(trimmed ? `/search?q=${encodeURIComponent(trimmed)}` : '/terms')
  }

  return (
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
  )
}
