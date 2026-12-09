import { colorOf, type Mode } from '../palette'
import type { MapThumbData } from '../types'

const W = 276
const H = 140
const CARD_W = 56
const CARD_H = 22
const PAD = 14

/** 사람 자리를 칸 안에 맞춘다. 자리가 없는 카드(자동 배치 전)는 원 둘레에 놓는다. */
export function layoutThumb(people: MapThumbData['people']): { x: number; y: number }[] {
  const placed = people.filter((p) => p.x != null && p.y != null) as { x: number; y: number }[]
  const n = people.length
  let k = 0
  const raw = people.map((p) => {
    if (p.x != null && p.y != null) return { x: p.x, y: p.y }
    // 원 위 자리: 자리 있는 카드들 범위(없으면 단위 원)에 맞춰 둔다
    const a = (2 * Math.PI * k++) / Math.max(1, n - placed.length) - Math.PI / 2
    return { x: Math.cos(a), y: Math.sin(a), circle: true }
  })
  if (placed.length) {
    const minX = Math.min(...placed.map((p) => p.x)), maxX = Math.max(...placed.map((p) => p.x))
    const minY = Math.min(...placed.map((p) => p.y)), maxY = Math.max(...placed.map((p) => p.y))
    const cx = (minX + maxX) / 2, cy = (minY + maxY) / 2
    const r = Math.max(maxX - minX, maxY - minY, 1) / 2
    for (const p of raw) if ('circle' in p) Object.assign(p, { x: cx + p.x * r, y: cy + p.y * r })
  }
  const xs = raw.map((p) => p.x), ys = raw.map((p) => p.y)
  const minX = Math.min(...xs), maxX = Math.max(...xs), minY = Math.min(...ys), maxY = Math.max(...ys)
  const boxW = W - 2 * PAD - CARD_W, boxH = H - 2 * PAD - CARD_H
  const s = Math.min(maxX > minX ? boxW / (maxX - minX) : Infinity, maxY > minY ? boxH / (maxY - minY) : Infinity)
  const scale = Number.isFinite(s) ? s : 0
  const midX = (minX + maxX) / 2, midY = (minY + maxY) / 2
  return raw.map((p) => ({ x: W / 2 + (p.x - midX) * scale, y: H / 2 + (p.y - midY) * scale }))
}

/** 카드 위 관계도 썸네일 (디자인 14장 "관계도 썸네일"). 이름·관계 이름 없이 모양만 그린다. */
export function MapThumb({ thumb, mode, emptyText }: { thumb: MapThumbData | null; mode: Mode; emptyText?: string }) {
  const people = thumb?.people ?? []
  if (!people.length)
    return <div className="map-thumb map-thumb-empty">{emptyText && <span className="mute small">{emptyText}</span>}</div>
  const at = layoutThumb(people)
  return (
    <div className="map-thumb">
      <svg width="100%" height={H} viewBox={`0 0 ${W} ${H}`} aria-hidden="true">
        {thumb!.lines.map((l, i) => {
          const a = at[l.a], b = at[l.b]
          if (!a || !b) return null
          // 살짝 휜 선: 같은 두 사람 사이 선이 여러 개여도 덜 겹친다
          const mx = (a.x + b.x) / 2 - (b.y - a.y) * 0.12, my = (a.y + b.y) / 2 + (b.x - a.x) * 0.12
          return (
            <path
              key={i}
              d={`M${a.x} ${a.y} Q${mx} ${my} ${b.x} ${b.y}`}
              fill="none"
              stroke={colorOf(l.color, mode)}
              strokeWidth={l.color ? 3 : 2}
              strokeDasharray={l.dashed ? '5 5' : undefined}
            />
          )
        })}
        {people.map((p, i) => {
          const x = at[i].x - CARD_W / 2, y = at[i].y - CARD_H / 2
          return (
            <g key={i}>
              <rect x={x} y={y} width={CARD_W} height={CARD_H} rx="8" fill="var(--card)" stroke={p.main ? 'var(--ink)' : 'var(--line)'} strokeWidth={p.main ? 1.5 : 1} />
              <rect x={x + 4} y={y + 4} width="14" height="14" rx="5" fill="var(--photo)" />
              <rect x={x + 22} y={y + 8} width="26" height="6" rx="3" fill="var(--line)" />
            </g>
          )
        })}
      </svg>
    </div>
  )
}
