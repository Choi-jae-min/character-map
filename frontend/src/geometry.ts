import type { Relation } from './types'

/** 카드 자리 (왼쪽 위 기준, 관계도 좌표) */
export interface Box {
  x: number
  y: number
  w: number
  h: number
}

export interface LabelSpot {
  rel: number // 관계 번호 (relations 배열의 위치)
  x: number
  y: number
}

/** 화면에 그리는 선 하나. 같은 두 사람 사이 관계가 3개 이상이면 여러 관계가 선 하나를 같이 쓴다. */
export interface Line {
  id: string
  a: string
  b: string
  rels: number[]
  d: string
  heads: string[]
  labels: LabelSpot[]
}

type P = { x: number; y: number }
type Rect = { l: number; t: number; r: number; b: number }

const ARROW_LEN = 14
const ARROW_HALF = 7
export const LABEL_H = 26
const LABEL_GAP = 4

/** 이름표 너비 대략값 (13px 굵은 글씨, 앞에 색 점) */
export function labelWidth(text: string) {
  return [...text].length * 13 + 38
}

const center = (b: Box) => ({ x: b.x + b.w / 2, y: b.y + b.h / 2 })
const hit = (a: Rect, b: Rect) => a.l < b.r && a.r > b.l && a.t < b.b && a.b > b.t
const bez = (p1: P, q: P, p2: P, u: number): P => ({
  x: (1 - u) * (1 - u) * p1.x + 2 * (1 - u) * u * q.x + u * u * p2.x,
  y: (1 - u) * (1 - u) * p1.y + 2 * (1 - u) * u * q.y + u * u * p2.y,
})

// 카드 중심에서 (tx, ty) 방향으로 가다가 카드 테두리(+gap)에 닿는 점
function edgePoint(b: Box, t: P, gap: number): P {
  const c = center(b)
  const dx = t.x - c.x
  const dy = t.y - c.y
  const k = Math.min(dx ? (b.w / 2 + gap) / Math.abs(dx) : Infinity, dy ? (b.h / 2 + gap) / Math.abs(dy) : Infinity, 1)
  return { x: c.x + dx * k, y: c.y + dy * k }
}

// 끝점 p에 꽂히는 화살촉 (q 쪽에서 들어온다)
function head(p: P, q: P) {
  const dx = p.x - q.x
  const dy = p.y - q.y
  const L = Math.hypot(dx, dy) || 1
  const ux = dx / L
  const uy = dy / L
  const bx = p.x - ux * ARROW_LEN
  const by = p.y - uy * ARROW_LEN
  return `M${p.x} ${p.y}L${bx - uy * ARROW_HALF} ${by + ux * ARROW_HALF}L${bx + uy * ARROW_HALF} ${by - ux * ARROW_HALF}Z`
}

/**
 * 모든 관계선의 모양과 이름표 자리를 한 번에 계산한다 (docs/DESIGN.md 7장).
 * - 모든 선은 살짝 휜다. 같은 두 사람 사이 관계가 2개면 양쪽으로 벌리고, 3개 이상이면 선 하나로 합친다.
 * - 선이 다른 인물 카드 밑을 지나가면 휘는 정도를 바꿔 돌아간다.
 * - 이름표가 카드나 다른 이름표와 겹치면 선을 따라 옮기고, 그래도 겹치면 선 옆으로 비킨다.
 */
export function layoutLines(relations: Relation[], boxes: Record<string, Box>): Line[] {
  const groups = new Map<string, number[]>()
  relations.forEach((r, i) => {
    if (!boxes[r.a] || !boxes[r.b]) return
    const key = [r.a, r.b].sort().join('\u0000')
    groups.set(key, [...(groups.get(key) ?? []), i])
  })

  const cards: (Rect & { name: string })[] = Object.entries(boxes).map(([name, b]) => ({
    name,
    l: b.x - 8,
    t: b.y - 8,
    r: b.x + b.w + 8,
    b: b.y + b.h + 8,
  }))

  // 1) 선 모양
  const lines: (Line & { p1: P; q: P; p2: P; nx: number; ny: number })[] = []
  for (const [key, idx] of groups) {
    const [n1, n2] = key.split('\u0000') // 이름순으로 정렬한 두 사람: 방향과 상관없이 같은 쪽으로 휜다
    const A = boxes[n1]
    const B = boxes[n2]
    const ca = center(A)
    const cb = center(B)
    const dx = cb.x - ca.x
    const dy = cb.y - ca.y
    const L = Math.hypot(dx, dy) || 1
    const nx = -dy / L
    const ny = dx / L
    const others = cards.filter((o) => o.name !== n1 && o.name !== n2)
    const ctrl = (bend: number) => ({ x: (ca.x + cb.x) / 2 + nx * bend, y: (ca.y + cb.y) / 2 + ny * bend })
    const clear = (bend: number) => {
      const c = ctrl(bend)
      for (let u = 0.08; u < 0.93; u += 0.04) {
        const p = bez(ca, c, cb, u)
        if (others.some((o) => p.x > o.l && p.x < o.r && p.y > o.t && p.y < o.b)) return false
      }
      return true
    }
    const route = (base: number) => {
      const tries = [0]
      for (let d = 40; d <= 360; d += 40) tries.push(d, -d)
      return tries.map((d) => base + d).find(clear) ?? base
    }

    const merged = idx.length >= 3
    const parts = merged ? [idx] : idx.map((i) => [i])
    parts.forEach((rels, k) => {
      const base = parts.length === 1 ? 18 : k === 0 ? 40 : -40
      const bend = route(base)
      const q = ctrl(bend)
      // 화살표가 어느 끝에 붙는지: 그 끝을 향하는 관계가 하나라도 있으면
      const toEnd = (name: string) =>
        rels.some((i) => relations[i].kind === 'both' || (relations[i].kind === 'one' && relations[i].b === name))
      const h1 = toEnd(n1)
      const h2 = toEnd(n2)
      const p1 = edgePoint(A, q, h1 ? 5 : 3)
      const p2 = edgePoint(B, q, h2 ? 5 : 3)
      const heads: string[] = []
      if (h1) heads.push(head(p1, q))
      if (h2) heads.push(head(p2, q))
      lines.push({
        id: `l${rels[0]}`,
        a: n1,
        b: n2,
        rels,
        d: `M${p1.x} ${p1.y}Q${q.x} ${q.y} ${p2.x} ${p2.y}`,
        heads,
        labels: [],
        p1,
        q,
        p2,
        nx,
        ny,
      })
    })
  }

  // 2) 이름표 자리. 합친 선은 이름표를 위아래로 쌓은 덩어리 하나로 본다.
  const placed: Rect[] = []
  for (const ln of lines) {
    const w = Math.max(...ln.rels.map((i) => labelWidth(relations[i].label)))
    const h = ln.rels.length * LABEL_H + (ln.rels.length - 1) * LABEL_GAP
    const cands: P[] = []
    for (const u of [0.5, 0.42, 0.58, 0.34, 0.66, 0.26, 0.74]) {
      for (const o of [0, 20, -20, 34, -34]) {
        const p = bez(ln.p1, ln.q, ln.p2, u)
        cands.push({ x: p.x + ln.nx * o, y: p.y + ln.ny * o })
      }
    }
    const rectAt = (c: P): Rect => ({ l: c.x - w / 2, r: c.x + w / 2, t: c.y - h / 2, b: c.y + h / 2 })
    const spot = cands.find((c) => !cards.some((o) => hit(rectAt(c), o)) && !placed.some((o) => hit(rectAt(c), o))) ?? cands[0]
    const r = rectAt(spot)
    placed.push({ l: r.l - 4, r: r.r + 4, t: r.t - 3, b: r.b + 3 })
    ln.labels = ln.rels.map((rel, k) => ({
      rel,
      x: Math.round(spot.x),
      y: Math.round(r.t + LABEL_H / 2 + k * (LABEL_H + LABEL_GAP)),
    }))
  }

  return lines.map(({ id, a, b, rels, d, heads, labels }) => ({ id, a, b, rels, d, heads, labels }))
}

/** 관계 수로 정하는 자동 주요 인물: 관계가 3개 이상이면서 가장 많은 인물의 60% 이상 */
export function autoMain(degree: Map<string, number>) {
  const top = Math.max(1, ...degree.values())
  return (name: string) => (degree.get(name) ?? 0) >= Math.max(3, top * 0.6)
}
