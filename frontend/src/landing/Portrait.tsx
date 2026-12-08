// 랜딩 예시 인물의 얼굴 그림. 직접 그린 단순 일러스트(실제 작품 그림 아님).
// 100×100 좌표로 그리고, 쓰는 쪽에서 크기를 맞춘다.
export type HairStyle = 'long' | 'wavy' | 'short' | 'slick' | 'bob' | 'topknot'

export interface Look {
  bg: string
  skin: string
  hair: string
  style: HairStyle
  outfit: string
  trim?: string
  beard?: boolean
  dead?: boolean
}

export const LOOKS: Record<string, Look> = {
  이서하: { bg: '#dfe6f3', skin: '#f6dcc8', hair: '#3a2a24', style: 'long', outfit: '#2c3e66', trim: '#f4f1ea' },
  카엘: { bg: '#e3e8ee', skin: '#efd2bb', hair: '#a89f8c', style: 'short', outfit: '#7d8a99', trim: '#4b5563' },
  '마르센 공작': { bg: '#ece1e4', skin: '#ecd0bb', hair: '#1d1b22', style: 'slick', outfit: '#5b2333', trim: '#c9a24a', beard: true },
  이도윤: { bg: '#e2ebe5', skin: '#f2d6c1', hair: '#3a2a24', style: 'short', outfit: '#2f5245', trim: '#e9e4d8' },
  레아: { bg: '#f3e3ea', skin: '#f8e0cf', hair: '#e2b866', style: 'wavy', outfit: '#b35a7c', trim: '#f7eef2' },
  백무현: { bg: '#e8e6e1', skin: '#e6c7ae', hair: '#9a9a9a', style: 'topknot', outfit: '#e9e7e2', trim: '#3b3b3b', beard: true },
  윤채린: { bg: '#e0eeec', skin: '#f6dcc8', hair: '#7a4a2c', style: 'bob', outfit: '#2f6f6a', trim: '#f4f1ea' },
}

function Hair({ l, back }: { l: Look; back: boolean }) {
  const c = l.hair
  if (back) {
    if (l.style === 'long') return <path d="M27 42 Q26 20 50 18 Q74 20 73 42 L76 92 L24 92 Z" fill={c} />
    if (l.style === 'wavy') return <path d="M26 42 Q25 18 50 17 Q75 18 74 42 Q80 60 74 72 Q80 84 72 94 L28 94 Q20 84 26 72 Q20 60 26 42 Z" fill={c} />
    if (l.style === 'bob') return <path d="M27 44 Q26 19 50 18 Q74 19 73 44 L74 66 Q62 70 50 68 Q38 70 26 66 Z" fill={c} />
    return null
  }
  switch (l.style) {
    case 'long':
    case 'wavy':
      return <path d="M30 44 Q30 22 50 21 Q70 22 70 44 Q62 30 50 31 Q40 30 30 44 Z" fill={c} />
    case 'bob':
      return <path d="M30 46 Q29 22 50 21 Q71 22 70 46 Q68 34 56 31 Q44 36 30 46 Z" fill={c} />
    case 'short':
      return <path d="M31 42 Q29 20 50 19 Q72 20 69 42 Q67 32 60 30 Q52 34 44 30 Q36 32 31 42 Z" fill={c} />
    case 'slick':
      return <path d="M31 40 Q31 20 50 19 Q69 20 69 40 Q66 30 50 28 Q36 29 31 40 Z" fill={c} />
    case 'topknot':
      return (
        <g fill={c}>
          <circle cx="50" cy="16" r="7" />
          <path d="M31 40 Q31 22 50 21 Q69 22 69 40 Q64 30 50 29 Q36 30 31 40 Z" />
        </g>
      )
  }
}

export function Portrait({ name, x, y, size, round = 12 }: { name: string; x: number; y: number; size: number; round?: number }) {
  const l = LOOKS[name]
  if (!l) return null
  const id = `pt-${name.replace(/\s/g, '')}-${size}`
  const k = size / 100
  return (
    <g transform={`translate(${x},${y})`} style={l.dead ? { filter: 'grayscale(1)' } : undefined}>
      <defs>
        <clipPath id={id}>
          <rect width={size} height={size} rx={round} />
        </clipPath>
      </defs>
      <g clipPath={`url(#${id})`}>
        <rect width={size} height={size} fill={l.bg} />
        <g transform={`scale(${k}) translate(50 50) scale(1.28) translate(-50 -47)`}>
          <Hair l={l} back />
          {/* 어깨와 옷 */}
          <path d="M14 104 Q16 74 50 70 Q84 74 86 104 Z" fill={l.outfit} />
          {l.trim && <path d="M40 72 L50 86 L60 72 Q55 70 50 70 Q45 70 40 72 Z" fill={l.trim} />}
          {/* 목과 얼굴 */}
          <rect x="44" y="58" width="12" height="14" rx="5" fill={l.skin} />
          <ellipse cx="50" cy="44" rx="19" ry="21" fill={l.skin} />
          {l.beard && <path d="M33 48 Q36 66 50 67 Q64 66 67 48 Q62 58 50 58 Q38 58 33 48 Z" fill={l.hair} opacity="0.9" />}
          <circle cx="43" cy="45" r="2" fill="#2a2320" />
          <circle cx="57" cy="45" r="2" fill="#2a2320" />
          <Hair l={l} back={false} />
        </g>
      </g>
    </g>
  )
}
