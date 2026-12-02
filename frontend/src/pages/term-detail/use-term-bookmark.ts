import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { SAVED_TERMS_KEY } from '@/components/term-list/use-saved-terms'
import { bookmarkApi } from '@/lib/api/endpoints'
import { isApiError } from '@/lib/api/error-message'
import type { Bookmark } from '@/lib/api/types'
import { useAuth } from '@/lib/auth/use-auth'

const BOOKMARK_LIST_KEY = ['bookmarks', 'list'] as const

/** 상세 화면에서 현재 용어의 북마크 상태와 추가·삭제·메모 수정을 다룬다. */
export function useTermBookmark(termId: number) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const queryKey = ['bookmarks', 'term', termId] as const

  const bookmark = useQuery({
    queryKey,
    queryFn: () => bookmarkApi.findByTermId(termId),
    enabled: user !== null,
  })

  const setBookmark = (value: Bookmark | null) => {
    queryClient.setQueryData(queryKey, value)
    void queryClient.invalidateQueries({ queryKey: BOOKMARK_LIST_KEY })
    void queryClient.invalidateQueries({ queryKey: SAVED_TERMS_KEY })
  }

  const add = useMutation({
    mutationFn: () => bookmarkApi.create({ termId }),
    onSuccess: setBookmark,
    onError: (error) => {
      // 다른 탭에서 이미 추가했다면 서버 상태로 다시 맞춘다.
      if (isApiError(error, 'DUPLICATE_BOOKMARK')) void queryClient.invalidateQueries({ queryKey })
    },
  })

  const remove = useMutation({
    mutationFn: (bookmarkId: number) => bookmarkApi.remove(bookmarkId),
    onSuccess: () => setBookmark(null),
  })

  const updateMemo = useMutation({
    mutationFn: ({ bookmarkId, memo }: { bookmarkId: number; memo: string | null }) =>
      bookmarkApi.updateMemo(bookmarkId, { memo }),
    onSuccess: setBookmark,
  })

  return { isLoggedIn: user !== null, bookmark, add, remove, updateMemo }
}

export type TermBookmarkState = ReturnType<typeof useTermBookmark>
