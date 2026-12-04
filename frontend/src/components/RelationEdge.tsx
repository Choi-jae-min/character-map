import { BaseEdge, EdgeLabelRenderer, useInternalNode, type Edge, type EdgeProps, type InternalNode } from '@xyflow/react'
import { CATEGORY_BY_ID } from '../categories'
import type { CategoryId } from '../types'

export type RelationData = {
  label: string
  cat: CategoryId
  offset: number // 같은 두 사람 사이에 선이 여러 개면 서로 다른 곡률로 벌린다
  flip: boolean
  dim: boolean
}
export type RelationEdgeType = Edge<RelationData, 'relation'>

function box(n: InternalNode) {
  const w = n.measured.width ?? 160
  const h = n.measured.height ?? 60
  const { x, y } = n.internals.positionAbsolute
  return { cx: x + w / 2, cy: y + h / 2, hw: w / 2, hh: h / 2 }
}

// 카드 중심에서 (tx, ty) 방향으로 가다가 카드 테두리에 닿는 점
function edgePoint(b: ReturnType<typeof box>, tx: number, ty: number, gap: number) {
  const dx = tx - b.cx
  const dy = ty - b.cy
  const t = Math.min(dx ? (b.hw + gap) / Math.abs(dx) : Infinity, dy ? (b.hh + gap) / Math.abs(dy) : Infinity, 1)
  return { x: b.cx + dx * t, y: b.cy + dy * t }
}

export function RelationEdge({ id, source, target, data, markerEnd, markerStart }: EdgeProps<RelationEdgeType>) {
  const s = useInternalNode(source)
  const t = useInternalNode(target)
  if (!s || !t || !data) return null

  const A = box(s)
  const B = box(t)
  const dx = B.cx - A.cx
  const dy = B.cy - A.cy
  const len = Math.max(Math.hypot(dx, dy), 1)
  const sign = data.flip ? -1 : 1
  const nx = (-dy / len) * sign
  const ny = (dx / len) * sign
  const bend = data.offset * Math.min(90, len * 0.4)
  const qx = (A.cx + B.cx) / 2 + nx * bend
  const qy = (A.cy + B.cy) / 2 + ny * bend

  const p1 = edgePoint(A, qx, qy, markerStart ? 6 : 2)
  const p2 = edgePoint(B, qx, qy, markerEnd ? 6 : 2)
  const path = `M ${p1.x} ${p1.y} Q ${qx} ${qy} ${p2.x} ${p2.y}`
  const lx = 0.25 * p1.x + 0.5 * qx + 0.25 * p2.x
  const ly = 0.25 * p1.y + 0.5 * qy + 0.25 * p2.y
  const color = CATEGORY_BY_ID[data.cat].color

  return (
    <>
      <BaseEdge
        id={id}
        path={path}
        markerEnd={markerEnd}
        markerStart={markerStart}
        className={data.dim ? 'dim' : ''}
        style={{ stroke: color, strokeWidth: 2.4 }}
      />
      <EdgeLabelRenderer>
        <div
          className={`rel-label${data.dim ? ' dim' : ''}`}
          style={{ transform: `translate(-50%, -50%) translate(${lx}px, ${ly}px)`, color, borderColor: color }}
        >
          {data.label}
        </div>
      </EdgeLabelRenderer>
    </>
  )
}
