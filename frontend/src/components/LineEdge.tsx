import { EdgeLabelRenderer, type Edge, type EdgeProps } from '@xyflow/react'

export type LineLook = {
  d: string
  heads: string[]
  color: string
  width: number
  casing: number
  dash: string | undefined
  opacity: number
  labels: { rel: number; x: number; y: number; text: string; tag: string; color: string; opacity: number; hot: boolean }[]
}

export type LineData = LineLook & { onHover: (rel: number | null) => void; firstRel: number }
export type LineEdgeType = Edge<LineData, 'line'>

/** 관계선 하나: 바탕색 테두리(casing) → 선 → 화살촉, 그리고 가운데 알약 이름표. */
export function LineSvg({ look, onEnter, onLeave }: { look: LineLook; onEnter?: () => void; onLeave?: () => void }) {
  return (
    <g style={{ opacity: look.opacity }} className="line">
      {onEnter && (
        <path d={look.d} fill="none" stroke="transparent" strokeWidth={16} className="line-hit" onMouseEnter={onEnter} onMouseLeave={onLeave} />
      )}
      <path d={look.d} fill="none" stroke="var(--bg)" strokeWidth={look.casing} strokeLinecap="round" />
      <path d={look.d} fill="none" stroke={look.color} strokeWidth={look.width} strokeLinecap="round" strokeDasharray={look.dash} />
      {look.heads.map((h, i) => (
        <path key={i} d={h} fill={look.color} />
      ))}
    </g>
  )
}

export function LabelPill({ l, onHover }: { l: LineLook['labels'][number]; onHover?: (rel: number | null) => void }) {
  return (
    <div
      className={`rel-label${l.hot ? ' hot' : ''}`}
      style={{ left: l.x, top: l.y, opacity: l.opacity, boxShadow: `0 0 0 1.5px ${l.color}, 0 0 0 5px var(--bg)` }}
      onMouseEnter={onHover && (() => onHover(l.rel))}
      onMouseLeave={onHover && (() => onHover(null))}
    >
      <i style={{ background: l.color }} />
      {l.text}
      {l.tag && <span className="tag">{l.tag}</span>}
    </div>
  )
}

export function LineEdge({ data }: EdgeProps<LineEdgeType>) {
  if (!data) return null
  return (
    <>
      <LineSvg look={data} onEnter={() => data.onHover(data.firstRel)} onLeave={() => data.onHover(null)} />
      <EdgeLabelRenderer>
        {data.labels.map((l) => (
          <LabelPill key={l.rel} l={l} onHover={data.onHover} />
        ))}
      </EdgeLabelRenderer>
    </>
  )
}
