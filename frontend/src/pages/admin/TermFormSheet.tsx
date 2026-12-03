import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Sheet, SheetClose, SheetContent, SheetDescription, SheetFooter, SheetHeader, SheetTitle } from '@/components/ui/sheet'
import { Textarea } from '@/components/ui/textarea'
import { termApi } from '@/lib/api/endpoints'
import { errorMessage } from '@/lib/api/error-message'
import type { TermSummary, TermWriteRequest } from '@/lib/api/types'
import { ALIAS_MAX_LENGTH, AliasInput } from './AliasInput'

const NAME_MAX_LENGTH = 100

interface TermFormSheetProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** 없으면 등록, 있으면 수정 */
  term: TermSummary | null
}

export function TermFormSheet({ open, onOpenChange, term }: TermFormSheetProps) {
  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent aria-describedby="term-form-description">
        {/* key로 대상이 바뀔 때마다 폼 상태를 초기화한다. */}
        <TermForm key={term?.id ?? 'new'} term={term} onDone={() => onOpenChange(false)} />
      </SheetContent>
    </Sheet>
  )
}

function TermForm({ term, onDone }: { term: TermSummary | null; onDone: () => void }) {
  const queryClient = useQueryClient()
  const [name, setName] = useState(term?.name ?? '')
  const [definition, setDefinition] = useState(term?.definition ?? '')
  const [aliases, setAliases] = useState<string[]>(term?.aliases ?? [])
  const [aliasDraft, setAliasDraft] = useState('')
  const [validationError, setValidationError] = useState<string | null>(null)

  const mutation = useMutation({
    mutationFn: (body: TermWriteRequest) => (term ? termApi.update(term.id, body) : termApi.create(body)),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['terms'] })
      onDone()
    },
  })

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    // Enter를 누르지 않고 남겨 둔 별칭도 함께 저장한다.
    const pending = aliasDraft.trim()
    const allAliases = pending && !aliases.includes(pending) ? [...aliases, pending] : aliases
    const trimmedName = name.trim()
    if (!trimmedName || trimmedName.length > NAME_MAX_LENGTH) {
      setValidationError(`용어명은 1~${NAME_MAX_LENGTH}자로 입력해 주세요.`)
      return
    }
    if (!definition.trim()) {
      setValidationError('정의를 입력해 주세요.')
      return
    }
    if (allAliases.some((alias) => alias.length > ALIAS_MAX_LENGTH)) {
      setValidationError(`별칭은 ${ALIAS_MAX_LENGTH}자 이하로 입력해 주세요.`)
      return
    }
    setValidationError(null)
    mutation.mutate({ name: trimmedName, definition: definition.trim(), aliases: allAliases })
  }

  const error = validationError ?? (mutation.isError ? errorMessage(mutation.error) : null)

  return (
    <form onSubmit={handleSubmit} className="flex h-full flex-col" noValidate>
      <SheetHeader>
        <SheetTitle>{term ? '용어 수정' : '용어 등록'}</SheetTitle>
        <SheetDescription id="term-form-description">
          {term ? `ID ${term.id}의 이름·정의·별칭을 바꿔요.` : '새 경제 용어를 사전에 추가해요.'}
        </SheetDescription>
      </SheetHeader>

      <div className="flex-1 space-y-5 overflow-y-auto px-6 pb-6">
        <FormField label="용어명" htmlFor="term-name">
          <Input
            id="term-name"
            className="h-11"
            maxLength={NAME_MAX_LENGTH}
            value={name}
            onChange={(event) => setName(event.target.value)}
            autoFocus
          />
        </FormField>
        <FormField label="정의" htmlFor="term-definition" hint="첫 문장이 상세 화면의 핵심 정의로 강조돼요.">
          <Textarea
            id="term-definition"
            className="min-h-48"
            value={definition}
            onChange={(event) => setDefinition(event.target.value)}
          />
        </FormField>
        <FormField label="별칭" htmlFor="term-alias">
          <AliasInput
            id="term-alias"
            aliases={aliases}
            onAliasesChange={setAliases}
            draft={aliasDraft}
            onDraftChange={setAliasDraft}
          />
        </FormField>
      </div>

      <SheetFooter className="items-center">
        {error && (
          <p role="alert" className="mr-auto text-sm font-medium text-grey-900">
            {error}
          </p>
        )}
        <SheetClose asChild>
          <Button type="button" variant="ghost">
            취소
          </Button>
        </SheetClose>
        <Button type="submit" disabled={mutation.isPending}>
          {term ? '수정 저장' : '등록'}
        </Button>
      </SheetFooter>
    </form>
  )
}
