import { forceCenter, forceCollide, forceLink, forceManyBody, forceSimulation, forceX, forceY } from 'd3-force'
import type { SimulationNodeDatum } from 'd3-force'
import type { Point, Relation } from './types'

// 카드 크기의 대략값. 위치는 카드의 왼쪽 위 기준으로 저장한다.
export const CARD_W = 168
export const CARD_H = 64

interface SimNode extends SimulationNodeDatum {
  id: string
}

/**
 * 위치가 없는 인물만 자동으로 배치한다.
 * 이미 위치가 있는 인물(사용자가 옮겼거나 전에 배치된 인물)은 고정해 둔다.
 */
export function placeMissing(names: string[], relations: Relation[], known: Record<string, Point>): Record<string, Point> {
  const missing = names.filter((n) => !known[n])
  if (missing.length === 0) return {}

  const nodes: SimNode[] = names.map((id) => {
    const p = known[id]
    return p ? { id, x: p.x + CARD_W / 2, y: p.y + CARD_H / 2, fx: p.x + CARD_W / 2, fy: p.y + CARD_H / 2 } : { id }
  })
  const links = relations.map((r) => ({ source: r.a, target: r.b }))

  const sim = forceSimulation(nodes)
    .force('link', forceLink<SimNode, { source: string; target: string }>(links).id((d) => d.id).distance(280).strength(0.35))
    .force('charge', forceManyBody().strength(-2600))
    .force('collide', forceCollide(CARD_W * 0.85))
    .force('x', forceX(0).strength(0.04))
    .force('y', forceY(0).strength(0.07))
    .stop()
  if (Object.keys(known).length === 0) sim.force('center', forceCenter(0, 0))
  sim.tick(400)

  const out: Record<string, Point> = {}
  for (const n of nodes) {
    if (!known[n.id]) out[n.id] = { x: Math.round((n.x ?? 0) - CARD_W / 2), y: Math.round((n.y ?? 0) - CARD_H / 2) }
  }
  return out
}
