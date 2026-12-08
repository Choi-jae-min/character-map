import { colorOf, PLAIN, type Mode } from '../palette'
import type { Mini } from './sample'

// 작품 카드용 작은 관계도. 가운데 1명과 네 귀퉁이 4명을 실루엣 동그라미로 그린다.
const POS = [
  [150, 78, 26],
  [60, 40, 18],
  [240, 40, 18],
  [62, 118, 18],
  [238, 118, 18],
] as const

let seq = 0

export function MiniMap({ mini, mode, label }: { mini: Mini; mode: Mode; label: string }) {
  const id = `mm${++seq}`
  return (
    <svg viewBox="0 0 300 156" width="100%" role="img" aria-label={`${label} 관계도 미리보기`}>
      {mini.rels.map(([a, b, c, dash], i) => {
        const [x1, y1] = POS[a]
        const [x2, y2] = POS[b]
        return (
          <path
            key={i}
            d={`M${x1} ${y1} Q${(x1 + x2) / 2} ${(y1 + y2) / 2 - 14} ${x2} ${y2}`}
            fill="none"
            stroke={c ? colorOf(c, mode) : PLAIN[mode]}
            strokeWidth={c ? 2.6 : 1.8}
            strokeDasharray={dash ? '5 4' : undefined}
          />
        )
      })}
      {mini.faces.map((src, i) => {
        const [x, y, r] = POS[i]
        return (
          <g key={i}>
            <clipPath id={`${id}-${i}`}>
              <circle cx={x} cy={y} r={r} />
            </clipPath>
            <circle cx={x} cy={y} r={r + 2} fill="var(--ink)" />
            <image href={src} x={x - r} y={y - r} width={r * 2} height={r * 2} clipPath={`url(#${id}-${i})`} />
          </g>
        )
      })}
    </svg>
  )
}
