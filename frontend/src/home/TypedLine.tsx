import { useEffect, useState } from 'react'

const LINES = ['카엘 → 이서하 : 짝사랑', '레아 ↔ 이서하 : 비밀 연인', '마르센 공작 → 이서하 : 원수', '백무현 → 이서하 : 스승']

function useReducedMotion() {
  const media = window.matchMedia('(prefers-reduced-motion: reduce)')
  const [reduce, setReduce] = useState(media.matches)
  useEffect(() => {
    const on = (e: MediaQueryListEvent) => setReduce(e.matches)
    media.addEventListener('change', on)
    return () => media.removeEventListener('change', on)
  }, [media])
  return reduce
}

/** 타자 치듯 바뀌는 관계 한 줄 (노란 형광펜). 움직임 줄이기 설정이면 첫 줄에서 멈춘다. */
export function TypedLine() {
  const reduce = useReducedMotion()
  const [pos, setPos] = useState({ li: 0, ci: LINES[0].length, hold: 0 })
  useEffect(() => {
    if (reduce) {
      setPos({ li: 0, ci: LINES[0].length, hold: 0 })
      return
    }
    setPos({ li: 0, ci: 0, hold: 0 })
    const t = setInterval(
      () =>
        setPos(({ li, ci, hold }) =>
          ci < LINES[li].length
            ? { li, ci: ci + 1, hold }
            : hold < 14
              ? { li, ci, hold: hold + 1 }
              : { li: (li + 1) % LINES.length, ci: 0, hold: 0 },
        ),
      110,
    )
    return () => clearInterval(t)
  }, [reduce])
  return (
    <p className="typed">
      <span className="vh">예: {LINES[0]}</span>
      <mark aria-hidden="true">
        {LINES[pos.li].slice(0, pos.ci)}
        <span className="caret">|</span>
      </mark>
    </p>
  )
}
