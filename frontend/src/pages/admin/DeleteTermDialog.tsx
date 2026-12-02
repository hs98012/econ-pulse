import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Button } from '@/components/ui/button'
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogFooter, DialogTitle } from '@/components/ui/dialog'
import { termApi } from '@/lib/api/endpoints'
import { errorMessage } from '@/lib/api/error-message'
import type { TermSummary } from '@/lib/api/types'

interface DeleteTermDialogProps {
  term: TermSummary | null
  onClose: () => void
}

export function DeleteTermDialog({ term, onClose }: DeleteTermDialogProps) {
  const queryClient = useQueryClient()
  const mutation = useMutation({
    mutationFn: (termId: number) => termApi.remove(termId),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['terms'] })
      void queryClient.invalidateQueries({ queryKey: ['popular'] })
      onClose()
    },
  })

  const handleOpenChange = (open: boolean) => {
    if (!open) {
      mutation.reset()
      onClose()
    }
  }

  return (
    <Dialog open={term !== null} onOpenChange={handleOpenChange}>
      <DialogContent>
        <DialogTitle>‘{term?.name}’을 삭제할까요?</DialogTitle>
        <DialogDescription asChild>
          <div className="space-y-2">
            <p>소프트 삭제예요. 데이터는 지우지 않고 비활성 상태로 바꿔 목록·검색·상세 화면에서 숨겨요.</p>
            <p>회원 단어장에 저장된 북마크는 남고 ‘삭제된 용어’로 표시돼요. 같은 이름·별칭으로 다시 등록할 수는 없어요.</p>
          </div>
        </DialogDescription>
        {mutation.isError && <p className="mt-3 text-sm text-grey-700">{errorMessage(mutation.error)}</p>}
        <DialogFooter>
          <DialogClose asChild>
            <Button variant="ghost">취소</Button>
          </DialogClose>
          <Button disabled={mutation.isPending || !term} onClick={() => term && mutation.mutate(term.id)}>
            삭제
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
