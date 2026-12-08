import { colorOf, PLAIN, type Mode } from '../palette'
import type { Mini } from './sample'

// 작품 카드용 작은 관계도. 가운데 1명과 네 귀퉁이 4명을 실루엣 동그라미로 그린다.
// big이면 미리보기 창용으로 인물 이름과 관계 이름도 쓴다.
const POS = [
  [150, 78, 26],
  [60, 40, 18],
  [240, 40, 18],
  [62, 118, 18],
  [238, 118, 18],
] as const

let seq = 0

export function MiniMap({ mini, mode, label, big }: { mini: Mini; mode: Mode; label: string; big?: boolean }) {
  const id = `mm${++seq}`
  // 선 모양과 관계 이름표 자리
  const curve = (a: number, b: number) => {
    const [x1, y1] = POS[a]
    const [x2, y2] = POS[b]
    let cx = (x1 + x2) / 2
    let cy = (y1 + y2) / 2 - 14
    let t = 0.5
    if (y1 === y2 && y1 > POS[0][1]) cy = y1 + 14 // 아래 두 사람 사이 선은 아래로 휜다 (가운데 얼굴 피하기)
    // 가운데 인물을 가로지르는 대각선은 아래로 크게 휘고, 이름표는 끝 쪽에 단다
    if (a !== 0 && b !== 0 && Math.hypot((x1 + x2) / 2 - POS[0][0], (y1 + y2) / 2 - POS[0][1]) < 30) {
      const len = Math.hypot(x2 - x1, y2 - y1)
      const s = (x2 - x1) / len > 0 ? 1 : -1
      cx = (x1 + x2) / 2 - ((y2 - y1) / len) * 60 * s
      cy = (y1 + y2) / 2 + ((x2 - x1) / len) * 60 * s
      t = x2 > x1 ? 0.7 : 0.3 // 오른쪽 끝 가까이
    }
    const u = 1 - t
    return {
      d: `M${x1} ${y1} Q${cx} ${cy} ${x2} ${y2}`,
      mx: u * u * x1 + 2 * t * u * cx + t * t * x2,
      my: u * u * y1 + 2 * t * u * cy + t * t * y2,
    }
  }
  return (
    <svg viewBox={big ? '0 -6 300 182' : '0 0 300 156'} width="100%" role="img" aria-label={`${label} 관계도 미리보기`}>
      {mini.rels.map(([a, b, c, dash], i) => (
        <path
          key={i}
          d={curve(a, b).d}
          fill="none"
          stroke={c ? colorOf(c, mode) : PLAIN[mode]}
          strokeWidth={c ? 2.6 : 1.8}
          strokeDasharray={dash ? '5 4' : undefined}
        />
      ))}
      {mini.faces.map((src, i) => {
        const [x, y, r] = POS[i]
        return (
          <g key={i}>
            <clipPath id={`${id}-${i}`}>
              <circle cx={x} cy={y} r={r} />
            </clipPath>
            <circle cx={x} cy={y} r={r + 2} fill="var(--ink)" />
            <image href={src} x={x - r} y={y - r} width={r * 2} height={r * 2} clipPath={`url(#${id}-${i})`} />
            {big && mini.names && (
              <text x={x} y={i <= 2 ? y - r - 6 : y + r + 13} textAnchor="middle" fontSize="9.5" fontWeight="700" fill="var(--ink)">
                {mini.names[i]}
              </text>
            )}
          </g>
        )
      })}
      {big &&
        mini.rels.map(([a, b, c, , name], i) => {
          if (!name) return null
          const { mx, my } = curve(a, b)
          const w = name.length * 9 + 12
          return (
            <g key={`l${i}`}>
              <rect x={mx - w / 2} y={my - 8} width={w} height={16} rx={8} fill="var(--card)" stroke={c ? colorOf(c, mode) : PLAIN[mode]} strokeWidth="1.4" />
              <text x={mx} y={my + 3.5} textAnchor="middle" fontSize="9" fontWeight="700" fill="var(--ink)">
                {name}
              </text>
            </g>
          )
        })}
    </svg>
  )
}
