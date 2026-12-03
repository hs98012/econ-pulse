import { useState, type KeyboardEvent } from 'react'
import { Input } from '@/components/ui/input'

export const ALIAS_MAX_LENGTH = 100

interface AliasInputProps {
  id: string
  aliases: string[]
  onAliasesChange: (aliases: string[]) => void
  draft: string
  onDraftChange: (draft: string) => void
}

/** 입력 후 Enter로 별칭 태그를 추가하고, 태그의 × 또는 빈 입력에서 Backspace로 지운다. */
export function AliasInput({ id, aliases, onAliasesChange, draft, onDraftChange }: AliasInputProps) {
  const [message, setMessage] = useState<string | null>(null)

  const addDraft = () => {
    const value = draft.trim()
    if (!value) return
    if (value.length > ALIAS_MAX_LENGTH) {
      setMessage(`별칭은 ${ALIAS_MAX_LENGTH}자 이하로 입력해 주세요.`)
      return
    }
    if (aliases.some((alias) => alias.toLowerCase() === value.toLowerCase())) {
      setMessage('이미 추가한 별칭이에요.')
      return
    }
    onAliasesChange([...aliases, value])
    onDraftChange('')
    setMessage(null)
  }

  const handleKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    // 한글 조합 중 Enter는 조합 확정이므로 태그를 만들지 않는다.
    if (event.nativeEvent.isComposing) return
    if (event.key === 'Enter') {
      event.preventDefault()
      addDraft()
    } else if (event.key === 'Backspace' && draft === '' && aliases.length > 0) {
      onAliasesChange(aliases.slice(0, -1))
    }
  }

  return (
    <div>
      {aliases.length > 0 && (
        <ul className="mb-2 flex flex-wrap gap-1.5" aria-label="추가한 별칭">
          {aliases.map((alias) => (
            <li
              key={alias}
              className="inline-flex items-center gap-1 rounded-md bg-grey-100 py-1 pr-1 pl-2.5 text-sm text-grey-700"
            >
              {alias}
              <button
                type="button"
                aria-label={`${alias} 별칭 삭제`}
                className="rounded px-1 text-grey-500 hover:bg-grey-200 hover:text-grey-800"
                onClick={() => onAliasesChange(aliases.filter((item) => item !== alias))}
              >
                ×
              </button>
            </li>
          ))}
        </ul>
      )}
      <Input
        id={id}
        className="h-11"
        placeholder="별칭 입력 후 Enter"
        value={draft}
        onChange={(event) => onDraftChange(event.target.value)}
        onKeyDown={handleKeyDown}
      />
      <p className="mt-1.5 text-sm text-grey-500">
        {message ?? '저장 시 공백·대소문자를 정리하고, 용어명과 같은 별칭은 빠져요.'}
      </p>
    </div>
  )
}
