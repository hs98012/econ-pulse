import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { bookmarkApi } from '@/lib/api/endpoints'
import { isApiError } from '@/lib/api/error-message'
import { useAuth } from '@/lib/auth/use-auth'

/** 단어장에 담긴 termId 집합. 북마크를 추가·삭제하는 곳은 이 키도 무효화한다. */
export const SAVED_TERMS_KEY = ['bookmarks', 'saved'] as const

/** 목록에서 용어별 저장 여부를 보여 주고 바로 저장한다. 빼기는 메모 확인이 필요해 상세·단어장 화면에서 한다. */
export function useSavedTerms() {
  const { user } = useAuth()
  const queryClient = useQueryClient()

  const saved = useQuery({
    queryKey: SAVED_TERMS_KEY,
    queryFn: async () => new Set((await bookmarkApi.listAll()).map((bookmark) => bookmark.termId)),
    enabled: user !== null,
  })

  const refresh = (termId: number) => {
    void queryClient.invalidateQueries({ queryKey: SAVED_TERMS_KEY })
    void queryClient.invalidateQueries({ queryKey: ['bookmarks', 'list'] })
    void queryClient.invalidateQueries({ queryKey: ['bookmarks', 'term', termId] })
  }

  const save = useMutation({
    mutationFn: (termId: number) => bookmarkApi.create({ termId }),
    onSuccess: (_, termId) => {
      queryClient.setQueryData<Set<number>>(SAVED_TERMS_KEY, (previous) => new Set(previous).add(termId))
      refresh(termId)
    },
    onError: (error, termId) => {
      // 다른 탭에서 이미 저장했다면 서버 상태로 다시 맞춘다.
      if (isApiError(error, 'DUPLICATE_BOOKMARK')) refresh(termId)
    },
  })

  return {
    isLoggedIn: user !== null,
    isReady: saved.isSuccess,
    isSaved: (termId: number) => saved.data?.has(termId) ?? false,
    save,
  }
}
