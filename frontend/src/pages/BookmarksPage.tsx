import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState } from '@/components/EmptyState'
import { ErrorState } from '@/components/ErrorState'
import { Pagination } from '@/components/Pagination'
import { SAVED_TERMS_KEY } from '@/components/term-list/use-saved-terms'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogFooter, DialogTitle } from '@/components/ui/dialog'
import { Skeleton } from '@/components/ui/skeleton'
import { Textarea } from '@/components/ui/textarea'
import { bookmarkApi } from '@/lib/api/endpoints'
import { errorMessage } from '@/lib/api/error-message'
import type { Bookmark } from '@/lib/api/types'
import { useListParams } from '@/lib/use-page-param'
import { cn, formatDate } from '@/lib/utils'
import { MEMO_MAX_LENGTH } from './term-detail/MemoSection'

const PAGE_SIZE = 20
const SKELETON_COUNT = 4

export function BookmarksPage() {
  const { page, setPage } = useListParams()
  const queryClient = useQueryClient()
  const [deleting, setDeleting] = useState<Bookmark | null>(null)
  const bookmarks = useQuery({
    queryKey: ['bookmarks', 'list', page, PAGE_SIZE],
    queryFn: () => bookmarkApi.list({ page, size: PAGE_SIZE }),
  })

  const remove = useMutation({
    mutationFn: (bookmark: Bookmark) => bookmarkApi.remove(bookmark.id),
    onSuccess: (_, bookmark) => {
      setDeleting(null)
      queryClient.removeQueries({ queryKey: ['bookmarks', 'term', bookmark.termId] })
      // 페이지의 마지막 항목을 지웠다면 앞 페이지로 이동한다.
      if (bookmarks.data?.content.length === 1 && page > 0) setPage(page - 1)
      void queryClient.invalidateQueries({ queryKey: ['bookmarks', 'list'] })
      void queryClient.invalidateQueries({ queryKey: SAVED_TERMS_KEY })
    },
  })

  return (
    <div>
      <h1 className="text-[28px] font-bold text-grey-900">내 단어장</h1>
      {bookmarks.data && <p className="mt-1 text-grey-500">{bookmarks.data.totalElements}개</p>}

      <div className="mt-8">
        {bookmarks.isPending ? (
          <div className="space-y-3">
            {Array.from({ length: SKELETON_COUNT }, (_, index) => (
              <Skeleton key={index} className="h-36 rounded-card" />
            ))}
          </div>
        ) : bookmarks.isError ? (
          <ErrorState error={bookmarks.error} onRetry={() => void bookmarks.refetch()} />
        ) : bookmarks.data.content.length === 0 ? (
          <EmptyState
            title="아직 저장한 용어가 없어요"
            description="용어 상세 화면에서 단어장에 저장할 수 있어요."
            action={
              <Button asChild>
                <Link to="/terms">용어 둘러보기</Link>
              </Button>
            }
          />
        ) : (
          <>
            <ul className="space-y-3">
              {bookmarks.data.content.map((bookmark) => (
                <li key={bookmark.id}>
                  <BookmarkCard bookmark={bookmark} onDelete={() => setDeleting(bookmark)} />
                </li>
              ))}
            </ul>
            <Pagination page={page} totalPages={bookmarks.data.totalPages} onChange={setPage} />
          </>
        )}
      </div>

      <Dialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <DialogContent>
          <DialogTitle>‘{deleting?.termName}’을 단어장에서 뺄까요?</DialogTitle>
          <DialogDescription>남겨 둔 메모도 함께 지워지고 되돌릴 수 없어요.</DialogDescription>
          {remove.isError && <p className="mt-3 text-sm text-grey-700">{errorMessage(remove.error)}</p>}
          <DialogFooter>
            <DialogClose asChild>
              <Button variant="ghost">취소</Button>
            </DialogClose>
            <Button disabled={remove.isPending} onClick={() => deleting && remove.mutate(deleting)}>
              빼기
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}

function BookmarkCard({ bookmark, onDelete }: { bookmark: Bookmark; onDelete: () => void }) {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(bookmark.memo ?? '')

  const update = useMutation({
    mutationFn: (memo: string | null) => bookmarkApi.updateMemo(bookmark.id, { memo }),
    onSuccess: (updated) => {
      setEditing(false)
      queryClient.setQueryData(['bookmarks', 'term', updated.termId], updated)
      void queryClient.invalidateQueries({ queryKey: ['bookmarks', 'list'] })
    },
  })

  const startEdit = () => {
    setDraft(bookmark.memo ?? '')
    update.reset()
    setEditing(true)
  }

  const save = () => {
    const memo = draft.trim()
    update.mutate(memo === '' ? null : memo)
  }

  return (
    <article className={cn('rounded-card bg-card p-6', !bookmark.termActive && 'opacity-60')}>
      <div className="flex items-start justify-between gap-4">
        <div className="flex min-w-0 flex-wrap items-center gap-2">
          {bookmark.termActive ? (
            <Link to={`/terms/${bookmark.termId}`} className="text-lg font-semibold text-grey-900 hover:underline">
              {bookmark.termName}
            </Link>
          ) : (
            <span className="text-lg font-semibold text-grey-900">{bookmark.termName}</span>
          )}
          {!bookmark.termActive && <Badge>삭제된 용어</Badge>}
        </div>
        {!editing && (
          <div className="flex shrink-0 gap-1">
            <Button variant="ghost" size="sm" onClick={startEdit}>
              메모 수정
            </Button>
            <Button variant="ghost" size="sm" onClick={onDelete}>
              삭제
            </Button>
          </div>
        )}
      </div>

      {editing ? (
        <div className="mt-3">
          <Textarea
            aria-label={`${bookmark.termName} 메모`}
            className="bg-background"
            maxLength={MEMO_MAX_LENGTH}
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            autoFocus
          />
          <div className="mt-2 flex items-center justify-between gap-2">
            <span className="text-sm text-grey-500 tabular-nums">
              {draft.length} / {MEMO_MAX_LENGTH}
            </span>
            <div className="flex items-center gap-2">
              {update.isError && <span className="text-sm text-grey-700">{errorMessage(update.error)}</span>}
              <Button variant="ghost" size="sm" onClick={() => setEditing(false)}>
                취소
              </Button>
              <Button size="sm" disabled={update.isPending} onClick={save}>
                저장
              </Button>
            </div>
          </div>
        </div>
      ) : (
        <p className={cn('mt-2 text-[15px] whitespace-pre-line', bookmark.memo ? 'text-grey-800' : 'text-grey-500')}>
          {bookmark.memo ?? '메모 없음'}
        </p>
      )}

      <p className="mt-4 text-sm text-grey-500">저장일 {formatDate(bookmark.createdAt)}</p>
    </article>
  )
}
