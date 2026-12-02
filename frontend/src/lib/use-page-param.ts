import { useSearchParams } from 'react-router'

/** URL의 page(0부터)·q 파라미터를 읽고 바꾼다. 새로고침·뒤로가기에도 목록 위치를 유지한다. */
export function useListParams() {
  const [searchParams, setSearchParams] = useSearchParams()
  const rawPage = Number(searchParams.get('page') ?? '0')
  const page = Number.isInteger(rawPage) && rawPage >= 0 ? rawPage : 0
  const q = searchParams.get('q') ?? ''

  const update = (next: { page?: number; q?: string }) => {
    const params = new URLSearchParams(searchParams)
    const nextQ = next.q ?? q
    const nextPage = next.page ?? page
    if (nextQ) params.set('q', nextQ)
    else params.delete('q')
    if (nextPage > 0) params.set('page', String(nextPage))
    else params.delete('page')
    setSearchParams(params)
  }

  return { page, q, setPage: (value: number) => update({ page: value }), setQuery: (value: string) => update({ q: value, page: 0 }) }
}
