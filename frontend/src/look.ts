import type { LineLook } from './components/LineEdge'
import type { Line } from './geometry'
import { lineColor, type Mode } from './palette'
import type { Relation } from './types'

export interface Focus {
  hover: number | null // 마우스를 올린 관계
  selected: string | null // 선택한 인물
  members: Set<string> | null // 소속 강조 중이면 그 소속 인물
}

/** 이 관계가 지금 흐리게 보여야 하는지 (선 강조 > 소속 강조 > 인물 선택 순) */
export function relDim(r: Relation, i: number, f: Focus, hoverLine: number[] | null) {
  if (f.hover !== null) return !(hoverLine ?? [f.hover]).includes(i)
  if (f.members) return !(f.members.has(r.a) && f.members.has(r.b))
  if (f.selected) return r.a !== f.selected && r.b !== f.selected
  return false
}

/** 이 인물이 지금 흐리게 보여야 하는지 */
export function personDim(name: string, relations: Relation[], f: Focus, related: Set<string> | null) {
  if (f.hover !== null) {
    const r = relations[f.hover]
    return !r || (r.a !== name && r.b !== name)
  }
  if (f.members) return !f.members.has(name)
  if (related) return !related.has(name)
  return false
}

export function tagOf(r: Relation) {
  return r.status === 'secret' ? '비밀' : r.status === 'ended' ? '끝남' : ''
}

/** 선 모양(geometry)에 색·굵기·흐림을 입힌다. */
export function buildLooks(lines: Line[], relations: Relation[], mode: Mode, colorAll: boolean, f: Focus): LineLook[] {
  const hoverLine = f.hover === null ? null : (lines.find((l) => l.rels.includes(f.hover!))?.rels ?? null)
  // 흐려진 선·이름표: 소속 강조면 0.1, 선 강조·인물 선택이면 0.12 (시안 Main edges.op)
  const faded = f.hover === null && f.members ? 0.1 : 0.12
  return lines.map((ln) => {
    const rs = ln.rels.map((i) => relations[i])
    // 합친 선은 별표 친 관계의 색을 따른다
    const lead = rs.find((r) => r.starred && r.status !== 'ended') ?? rs[0]
    const color = lineColor(lead, mode, colorAll)
    const hot = hoverLine !== null && ln.rels.some((i) => hoverLine.includes(i))
    const touch = !!f.selected && (ln.a === f.selected || ln.b === f.selected)
    const dim = ln.rels.every((i) => relDim(relations[i], i, f, hoverLine))
    const strong = lead.starred || colorAll
    const width = hot ? 4 : touch ? 3.2 : strong && lead.status !== 'ended' ? 3 : 2
    return {
      d: ln.d,
      heads: ln.heads,
      color,
      width,
      casing: width + (hot || touch ? 6 : 5),
      dash: rs.every((r) => r.status === 'secret') ? '7 6' : undefined,
      opacity: dim ? faded : 1,
      labels: ln.labels.map((l) => {
        const r = relations[l.rel]
        return {
          rel: l.rel,
          x: l.x,
          y: l.y,
          text: r.label,
          tag: tagOf(r),
          color: lineColor(r, mode, colorAll),
          opacity: relDim(r, l.rel, f, hoverLine) ? faded : 1,
          hot: f.hover === l.rel || (hot && ln.rels.length === 1),
        }
      }),
    }
  })
}
