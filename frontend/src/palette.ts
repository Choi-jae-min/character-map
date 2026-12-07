// 관계 색 견본 8개 (docs/DESIGN.md 3장). 저장은 색 이름(슬롯)으로 하고, 모드마다 단계만 바꾼다.
export type Mode = 'light' | 'dark'

export const SWATCHES = [
  { id: 'blue', name: '파랑', light: '#2a6fd1', dark: '#338ced' },
  { id: 'orange', name: '주황', light: '#c85a12', dark: '#e76624' },
  { id: 'teal', name: '청록', light: '#00866b', dark: '#00a888' },
  { id: 'yellow', name: '노랑', light: '#9e6c00', dark: '#d28e05' },
  { id: 'pink', name: '분홍', light: '#c2368a', dark: '#e24d8b' },
  { id: 'green', name: '초록', light: '#3d7f1f', dark: '#0aac23' },
  { id: 'purple', name: '보라', light: '#6a4ce2', dark: '#9887ef' },
  { id: 'red', name: '빨강', light: '#c9302c', dark: '#eb6263' },
] as const

const BY_ID: Record<string, (typeof SWATCHES)[number]> = Object.fromEntries(SWATCHES.map((s) => [s.id, s]))

/** 주요 관계가 아닌 선 (진회색) */
export const PLAIN = { light: '#6b6e78', dark: '#8a8d98' }
/** 끝난 관계 (연회색) */
export const ENDED = { light: '#b9bbc3', dark: '#4a4d57' }
export const BG = { light: '#fbfbfc', dark: '#0f1014' }

export function colorOf(slot: string | null, mode: Mode): string {
  if (!slot) return PLAIN[mode]
  if (slot.startsWith('#')) return slot
  return BY_ID[slot]?.[mode] ?? PLAIN[mode]
}

export function colorName(slot: string | null): string {
  if (!slot) return '색 없음'
  if (slot.startsWith('#')) return `직접 고른 색 ${slot}`
  return BY_ID[slot]?.name ?? slot
}

/** 선과 이름표 테두리에 실제로 쓰는 색. 주요 관계만 색, 끝난 관계는 연회색. */
export function lineColor(r: { color: string | null; starred: boolean; status: string }, mode: Mode, colorAll: boolean) {
  if (r.status === 'ended') return ENDED[mode]
  if (!r.starred && !colorAll) return PLAIN[mode]
  return colorOf(r.color, mode)
}

/** 새 관계의 색: 같은 이름에 고른 색이 있으면 그 색, 없으면 견본을 차례로. */
export function suggestColor(label: string, labelColors: Record<string, string>, index: number): string {
  return labelColors[label] ?? SWATCHES[index % SWATCHES.length].id
}

// WCAG 상대 휘도와 대비
function lum(hex: string) {
  const n = parseInt(hex.slice(1), 16)
  const ch = [(n >> 16) & 255, (n >> 8) & 255, n & 255].map((v) => {
    const c = v / 255
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2]
}
export function contrast(a: string, b: string) {
  const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p)
  return (x + 0.05) / (y + 0.05)
}
/** 직접 고른 색이 두 모드 바탕 중 하나라도 3:1이 안 되면 true */
export function tooFaint(hex: string) {
  return contrast(hex, BG.light) < 3 || contrast(hex, BG.dark) < 3
}
