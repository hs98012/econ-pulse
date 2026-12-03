import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import { errorMessage } from '@/lib/api/error-message'
import type { Bookmark } from '@/lib/api/types'
import type { TermBookmarkState } from './use-term-bookmark'

export const MEMO_MAX_LENGTH = 500

interface MemoSectionProps {
  bookmark: Bookmark
  updateMemo: TermBookmarkState['updateMemo']
}

/** 북마크한 용어의 "내 메모". 상세 화면에서 바로 고쳐 저장한다. */
export function MemoSection({ bookmark, updateMemo }: MemoSectionProps) {
  const [draft, setDraft] = useState(bookmark.memo ?? '')
  const changed = draft.trim() !== (bookmark.memo ?? '')

  const handleSave = () => {
    const memo = draft.trim()
    updateMemo.mutate({ bookmarkId: bookmark.id, memo: memo === '' ? null : memo })
  }

  return (
    <section aria-labelledby="memo-heading" className="mt-12 max-w-[720px] rounded-card bg-section p-6">
      <h2 id="memo-heading" className="text-lg font-bold text-grey-900">
        내 메모
      </h2>
      <Textarea
        aria-label="내 메모"
        className="mt-3 bg-background"
        placeholder="이 용어에 대해 기억하고 싶은 내용을 적어 두세요."
        maxLength={MEMO_MAX_LENGTH}
        value={draft}
        onChange={(event) => setDraft(event.target.value)}
      />
      <div className="mt-3 flex items-center justify-between gap-3">
        <span className="text-sm text-grey-500 tabular-nums">
          {draft.length} / {MEMO_MAX_LENGTH}
        </span>
        <div className="flex items-center gap-3">
          {updateMemo.isError && <span className="text-sm text-grey-700">{errorMessage(updateMemo.error)}</span>}
          {updateMemo.isSuccess && !changed && <span className="text-sm text-grey-500">저장했어요</span>}
          <Button variant="secondary" size="sm" disabled={!changed || updateMemo.isPending} onClick={handleSave}>
            메모 저장
          </Button>
        </div>
      </div>
    </section>
  )
}
