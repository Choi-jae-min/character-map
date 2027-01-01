import { coverOf } from './covers'

/** 작품 기본 표지. 제목은 늘 표지 밖에 글자로 있으므로 그림은 장식이다. rank를 주면 순위 숫자를 얹는다. */
export function Cover({ workId, rank }: { workId: number; rank?: number }) {
  const { color, src } = coverOf(workId)
  return (
    <span className="cover" style={{ background: color }} aria-hidden="true">
      <img src={src} alt="" width={640} height={640} loading="lazy" decoding="async" />
      {rank && <b>{rank}</b>}
    </span>
  )
}
