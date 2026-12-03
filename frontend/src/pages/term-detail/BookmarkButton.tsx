import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { Button } from '@/components/ui/button'
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogFooter, DialogTitle } from '@/components/ui/dialog'
import { errorMessage } from '@/lib/api/error-message'
import type { TermBookmarkState } from './use-term-bookmark'

export function BookmarkButton({ state }: { state: TermBookmarkState }) {
  const navigate = useNavigate()
  const location = useLocation()
  const [confirmOpen, setConfirmOpen] = useState(false)
  const { isLoggedIn, bookmark, add, remove } = state

  if (!isLoggedIn) {
    const redirect = encodeURIComponent(location.pathname + location.search)
    return <Button onClick={() => navigate(`/login?redirect=${redirect}`)}>단어장에 저장</Button>
  }
  if (bookmark.isPending) {
    return (
      <Button variant="secondary" disabled>
        확인 중
      </Button>
    )
  }

  const saved = bookmark.data ?? null
  const error = add.error ?? remove.error

  const handleRemove = () => {
    if (!saved) return
    remove.mutate(saved.id, { onSuccess: () => setConfirmOpen(false) })
  }

  return (
    <div className="flex flex-col items-end gap-1">
      {saved ? (
        <Button
          variant="secondary"
          aria-pressed
          disabled={remove.isPending}
          onClick={() => (saved.memo ? setConfirmOpen(true) : handleRemove())}
        >
          저장됨
        </Button>
      ) : (
        <Button aria-pressed={false} disabled={add.isPending} onClick={() => add.mutate()}>
          단어장에 저장
        </Button>
      )}
      {error && <p className="text-sm text-grey-700">{errorMessage(error)}</p>}

      <Dialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <DialogContent>
          <DialogTitle>단어장에서 뺄까요?</DialogTitle>
          <DialogDescription>남겨 둔 메모도 함께 지워져요.</DialogDescription>
          <DialogFooter>
            <DialogClose asChild>
              <Button variant="ghost">취소</Button>
            </DialogClose>
            <Button onClick={handleRemove} disabled={remove.isPending}>
              빼기
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}
