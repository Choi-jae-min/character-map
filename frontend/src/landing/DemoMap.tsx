import { colorOf, ENDED, PLAIN, type Mode } from '../palette'
import { hasPortrait, Portrait } from './Portrait'

// 랜딩 전용 예시 관계도. 실제 앱과 같은 규칙(주요 관계만 색, 나머지 진회색, 끝난 관계 연회색, 점선 = 비밀)으로 그린다.
export interface DemoPerson {
  n: string
  x: number
  y: number
  main?: boolean
  badge?: string
  dead?: boolean
}
export interface DemoRel {
  a: string
  b: string
  k: 'one' | 'both' | 'none'
  l: string
  /** 색 이름. 없으면 주요 관계가 아님(진회색) */
  c?: string
  ended?: boolean
  secret?: boolean
  bend?: number
  lx?: number
  ly?: number
}

const T = {
  light: { bg: '#fbfbfc', card: '#ffffff', line: '#e3e4e9', ink: '#16161a', mute: '#5d5f69', photo: '#eceef2', badge: '#f0f0f3', grid: '#f0f1f5', gridM: '#e3e6ec' },
  dark: { bg: '#0f1014', card: '#1d2029', line: '#2a2d37', ink: '#ececf1', mute: '#a3a6b1', photo: '#262a34', badge: '#2a2e3a', grid: '#171a21', gridM: '#1f232c' },
}

const boxOf = (p: DemoPerson) => (p.main ? { w: 172, h: 64 } : { w: 150, h: 54 })

export function DemoMap({ id, mode, w, h, people, rels }: { id: string; mode: Mode; w: number; h: number; people: DemoPerson[]; rels: DemoRel[] }) {
  const t = T[mode]
  const P = Object.fromEntries(people.map((p) => [p.n, p]))
  const colorFor = (r: DemoRel) => (r.ended ? ENDED[mode] : r.c ? colorOf(r.c, mode) : PLAIN[mode])
  const lines = rels.map((r, i) => {
    const a = P[r.a]
    const b = P[r.b]
    const bend = r.bend ?? 0.12
    const cx = (a.x + b.x) / 2 - (b.y - a.y) * bend
    const cy = (a.y + b.y) / 2 + (b.x - a.x) * bend
    // 카드 가장자리에서 시작하고 끝나게
    const clip = (p: DemoPerson) => {
      const bx = boxOf(p)
      const vx = cx - p.x
      const vy = cy - p.y
      const k = Math.min((bx.w / 2 + 6) / Math.abs(vx || 1e-6), (bx.h / 2 + 6) / Math.abs(vy || 1e-6))
      return { x: p.x + vx * k, y: p.y + vy * k }
    }
    const A = clip(a)
    const B = clip(b)
    const col = colorFor(r)
    const strong = !!r.c && !r.ended
    return {
      key: `${r.a}-${r.b}-${i}`,
      d: `M${A.x},${A.y} Q${cx},${cy} ${B.x},${B.y}`,
      col,
      sw: strong ? 3 : 2,
      r,
      label: { x: (A.x + 2 * cx + B.x) / 4 + (r.lx ?? 0), y: (A.y + 2 * cy + B.y) / 4 + (r.ly ?? 0), text: r.l + (r.ended ? ' · 끝남' : '') },
    }
  })
  const marker = (col: string) => `${id}-m-${col.slice(1)}`
  const cols = [...new Set(lines.map((l) => l.col))]
  return (
    <svg viewBox={`0 0 ${w} ${h}`} width="100%" role="img" aria-label="등장인물 관계도 예시" className="demo-map">
      <defs>
        <pattern id={`${id}-g`} width="24" height="24" patternUnits="userSpaceOnUse">
          <path d="M24 0H0V24" fill="none" stroke={t.grid} strokeWidth="1" />
        </pattern>
        <pattern id={`${id}-G`} width="120" height="120" patternUnits="userSpaceOnUse">
          <rect width="120" height="120" fill={`url(#${id}-g)`} />
          <path d="M120 0H0V120" fill="none" stroke={t.gridM} strokeWidth="1" />
        </pattern>
        {cols.map((c) => (
          <marker key={c} id={marker(c)} viewBox="0 0 10 10" refX="9" refY="5" markerWidth="5" markerHeight="5" orient="auto-start-reverse">
            <path d="M0 0L10 5L0 10z" fill={c} />
          </marker>
        ))}
      </defs>
      <rect width={w} height={h} fill={t.bg} />
      <rect width={w} height={h} fill={`url(#${id}-G)`} />
      {lines.map((l) => (
        <g key={l.key}>
          <path d={l.d} fill="none" stroke={t.bg} strokeWidth={l.sw + 5} strokeLinecap="round" />
          <path
            d={l.d}
            fill="none"
            stroke={l.col}
            strokeWidth={l.sw}
            strokeLinecap="round"
            strokeDasharray={l.r.secret ? '7 6' : undefined}
            markerEnd={l.r.k !== 'none' ? `url(#${marker(l.col)})` : undefined}
            markerStart={l.r.k === 'both' ? `url(#${marker(l.col)})` : undefined}
          />
        </g>
      ))}
      {lines.map(({ key, label, col }) => {
        const lw = label.text.length * 12.5 + 30
        return (
          <g key={`l-${key}`} transform={`translate(${label.x - lw / 2},${label.y - 13})`}>
            <rect width={lw} height="26" rx="13" fill={t.card} stroke={col} strokeWidth="1.5" />
            <circle cx="13" cy="13" r="4" fill={col} />
            <text x="23" y="17.5" fontSize="12.5" fill={t.ink}>
              {label.text}
            </text>
          </g>
        )
      })}
      {people.map((p) => {
        const b = boxOf(p)
        const th = p.main ? 44 : 36
        return (
          <g key={p.n} transform={`translate(${p.x - b.w / 2},${p.y - b.h / 2})`} opacity={p.dead ? 0.55 : 1} style={p.dead ? { filter: 'grayscale(1)' } : undefined}>
            <rect width={b.w} height={b.h} rx="16" fill={t.card} stroke={p.main ? t.ink : t.line} strokeWidth={p.main ? 2 : 1} />
            {hasPortrait(p.n) ? (
              <Portrait name={p.n} x={9} y={(b.h - th) / 2} size={th} />
            ) : (
              <>
                <rect x="9" y={(b.h - th) / 2} width={th} height={th} rx="12" fill={t.photo} />
                <circle cx={9 + th / 2} cy={b.h / 2 - 4} r={th * 0.16} fill={t.mute} opacity=".35" />
                <path d={`M${9 + th * 0.25} ${b.h / 2 + th * 0.3} q${th * 0.25} -${th * 0.32} ${th * 0.5} 0`} fill={t.mute} opacity=".35" />
              </>
            )}
            <text x={th + 19} y={p.badge ? b.h / 2 - 3 : b.h / 2 + 5} fontSize={p.main ? 15 : 14} fontWeight="700" fill={t.ink}>
              {p.n}
            </text>
            {p.badge && (
              <g transform={`translate(${th + 19},${b.h / 2 + 4})`}>
                <rect width={p.badge.length * 11 + 12} height="18" rx="6" fill={t.badge} />
                <text x="6" y="13" fontSize="11" fill={t.mute}>
                  {p.badge}
                </text>
              </g>
            )}
          </g>
        )
      })}
    </svg>
  )
}
