import { CATEGORIES, CATEGORY_BY_NAME } from './categories'
import type { CategoryId, Direction, Parsed, Relation } from './types'

// "A → B : 관계" / "A ↔ B : 관계" / "A - B : 관계" / "A ← B : 관계"
const LINE = /^(.+?)\s*(<->|↔|<-|←|->|→|-)\s*(.+?)\s*[:：]\s*(.+)$/

export function categorize(rawLabel: string): { cat: CategoryId; label: string } {
  const forced = rawLabel.match(/\[(동료|적|연인|가족|기타)\]\s*$/)
  if (forced) {
    return { cat: CATEGORY_BY_NAME[forced[1]].id, label: rawLabel.slice(0, forced.index).trim() }
  }
  for (const c of CATEGORIES) {
    if (c.keywords.some((k) => rawLabel.includes(k))) return { cat: c.id, label: rawLabel }
  }
  return { cat: 'etc', label: rawLabel }
}

export function parse(text: string): Parsed {
  const names: string[] = []
  const seen = new Set<string>()
  const relations: Relation[] = []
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
      const kind: Direction = op === '-' ? 'none' : op === '<->' || op === '↔' ? 'both' : 'one'
      if (a === b) {
        badLines.push(i + 1)
        return
      }
      addName(a)
      addName(b)
      relations.push({ a, b, kind, ...categorize(m[4].trim()) })
    } else if (/[→↔:：<>]/.test(line)) {
      badLines.push(i + 1)
    } else {
      addName(line)
    }
  })
  return { names, relations, badLines }
}
