import type { Direction, RelStatus } from './types'

// "A → B : 관계" / "A ↔ B : 관계" / "A - B : 관계" / "A ← B : 관계"
const LINE = /^(.+?)\s*(<->|↔|<-|←|->|→|–|-)\s*(.+?)\s*[:：]\s*(.+)$/

export interface ParsedLine {
  a: string
  b: string
  kind: Direction
  label: string
  status: RelStatus
}

export interface ParsedText {
  names: string[]
  relations: ParsedLine[]
  badLines: number[]
}

/**
 * "글로 한꺼번에 입력"과 예전 저장 글(relationsText)을 해석한다.
 * 끝에 [비밀] / [끝남]을 붙이면 숨긴 관계, 끝난 관계가 된다.
 * 예전 형식의 색 표시([적] [연인] …)는 이제 쓰지 않으므로 지운다.
 */
export function parseText(text: string): ParsedText {
  const names: string[] = []
  const seen = new Set<string>()
  const relations: ParsedLine[] = []
  const badLines: number[] = []
  const addName = (n: string) => {
    if (!seen.has(n)) {
      seen.add(n)
      names.push(n)
    }
  }

  text.split('\n').forEach((raw, i) => {
    const line = raw.trim()
    if (!line || line.startsWith('#')) return
    const m = line.match(LINE)
    if (m) {
      let a = m[1].trim()
      let b = m[3].trim()
      let op = m[2]
      if (op === '<-' || op === '←') {
        ;[a, b] = [b, a]
        op = '→'
      }
      const kind: Direction = op === '-' || op === '–' ? 'none' : op === '<->' || op === '↔' ? 'both' : 'one'
      let label = m[4].trim()
      let status: RelStatus = 'open'
      for (;;) {
        const tag = label.match(/\s*\[(비밀|끝남|동료|적|연인|가족|기타)\]\s*$/)
        if (!tag) break
        if (tag[1] === '비밀') status = 'secret'
        if (tag[1] === '끝남') status = 'ended'
        label = label.slice(0, tag.index).trim()
      }
      if (a === b || !label) {
        badLines.push(i + 1)
        return
      }
      addName(a)
      addName(b)
      relations.push({ a, b, kind, label, status })
    } else if (/[→↔:：<>]/.test(line)) {
      badLines.push(i + 1)
    } else {
      addName(line)
    }
  })
  return { names, relations, badLines }
}

export const ARROW: Record<Direction, string> = { one: '→', both: '↔', none: '–' }

/** 관계 목록을 글로 바꾼다 ("글로 한꺼번에 입력" 창에 채울 때). */
export function toText(rels: { a: string; b: string; kind: Direction; label: string; status: RelStatus }[], loners: string[]) {
  const lines = rels.map((r) => {
    const tag = r.status === 'secret' ? ' [비밀]' : r.status === 'ended' ? ' [끝남]' : ''
    return `${r.a} ${r.kind === 'none' ? '-' : ARROW[r.kind]} ${r.b} : ${r.label}${tag}`
  })
  return [...loners, ...lines].join('\n')
}
