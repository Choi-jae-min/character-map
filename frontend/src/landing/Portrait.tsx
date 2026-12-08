// 랜딩 예시 인물의 실루엣 초상. 그림은 쨈이 ChatGPT 이미지 생성으로 만든 것을 잘라 쓴다 (public/portraits).
const FILES: Record<string, string> = {
  이서하: 'seoha',
  카엘: 'kael',
  '마르센 공작': 'marsen',
  이도윤: 'doyun',
  레아: 'lea',
  백무현: 'muhyun',
  윤채린: 'chaerin',
}

export const hasPortrait = (name: string) => name in FILES

export function Portrait({ name, x, y, size, round = 12 }: { name: string; x: number; y: number; size: number; round?: number }) {
  const file = FILES[name]
  if (!file) return null
  const id = `pt-${file}-${size}-${Math.round(x)}-${Math.round(y)}`
  return (
    <g>
      <defs>
        <clipPath id={id}>
          <rect x={x} y={y} width={size} height={size} rx={round} />
        </clipPath>
      </defs>
      <rect x={x} y={y} width={size} height={size} rx={round} fill="#fcf7f1" />
      <image href={`/portraits/${file}.webp`} x={x} y={y} width={size} height={size} clipPath={`url(#${id})`} preserveAspectRatio="xMidYMid slice" />
    </g>
  )
}
