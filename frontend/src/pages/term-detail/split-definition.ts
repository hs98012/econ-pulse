export interface SplitDefinition {
  lead: string
  rest: string
}

// 문장 부호 뒤에 공백이나 끝이 와야 문장 끝으로 본다. "2.5%" 같은 소수점은 나누지 않는다.
const FIRST_SENTENCE = /^([\s\S]+?[.!?。])(?:\s+|$)/

/** 정의의 첫 문장(핵심 정의)과 나머지(상세 정의)를 나눈다. */
export function splitDefinition(definition: string): SplitDefinition {
  const text = definition.trim()
  const match = FIRST_SENTENCE.exec(text)
  if (!match) return { lead: text, rest: '' }
  return { lead: match[1], rest: text.slice(match[0].length).trim() }
}
