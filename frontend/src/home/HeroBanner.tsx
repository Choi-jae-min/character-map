import { useEffect, useRef, useState, type CSSProperties, type PointerEvent } from 'react'
import { NextIcon, PrevIcon } from '../components/icons'
import { HeroCast } from './HeroCast'

interface Props {
  /** "관계도 그리기"를 누르면 작품 검색칸으로 간다 */
  onStart: () => void
}

const SLIDES = [
  {
    id: 'cast',
    color: '#8d1730',
    title: ['읽다가 헷갈리면', '관계도부터'],
    text: ['누가 누구를 좋아하고 배신했는지,', '한 줄씩 적으면 이어져요.'],
    figure: null,
  },
  {
    id: 'snapshot',
    color: '#8a6410',
    title: ['몇 화까지', '읽으셨나요?'],
    text: ['시점별로 나눠 그리고,', '읽은 만큼만 열어 보세요.'],
    figure: '/covers/s12-v1.webp',
  },
  {
    id: 'together',
    color: '#1f6557',
    title: ['같이 읽는 친구와', '같이 그려요'],
    text: ['관계도에 초대하면', '함께 고칠 수 있어요.'],
    figure: '/covers/s08-v1.webp',
  },
] as const

const N = SLIDES.length
const MOVE_MS = 450
/** 이만큼 끌기 전까지는 그냥 누른 것으로 본다 (px) */
const DRAG_START = 6
const mod = (i: number) => ((i % N) + N) % N

/** 배너가 pos만큼 넘어갔을 때 i번째 박스의 자리. --d: 가운데에서 몇 칸 떨어졌는지(-1.5~1.5) */
const place = (i: number, pos: number) => {
  const d = mod(i - pos + N / 2) - N / 2
  const far = Math.abs(d)
  return {
    '--d': d.toFixed(4),
    '--near': Math.min(far, 1).toFixed(4),
    // 한쪽 끝에서 반대쪽 끝으로 돌아가는 박스는 옅어졌다가 다시 나타난다
    '--show': Math.min(1, Math.max(0, 3 - 2 * far)).toFixed(4),
    '--z': far < 0.5 ? '2' : far <= 1 ? '1' : '0',
  }
}
const FIRST = SLIDES.map((s, i) => ({ background: s.color, ...place(i, 0) }) as CSSProperties)

/** 홈 큰 배너 3장 (디자인 14장). 저절로 넘어가지 않고, 화살표를 누르거나 끌어서 넘긴다.
    박스 자체가 가운데와 양옆 사이를 오간다. 자리와 크기는 stage.css가 --d로 정한다. */
export function HeroBanner({ onStart }: Props) {
  const [at, setAt] = useState(0)
  const cards = useRef<(HTMLDivElement | null)[]>([])
  // 움직이는 동안의 값은 화면을 다시 그리지 않고 박스에 바로 쓴다. 1 늘면 다음 장이다.
  const pos = useRef(0)
  const target = useRef(0)
  const frame = useRef(0)
  const drag = useRef<{ id: number; x: number; pos: number; step: number; lastX: number; lastT: number; v: number; on: boolean } | null>(null)
  const dragged = useRef(false)

  const paint = (p: number) => {
    pos.current = p
    cards.current.forEach((el, i) => {
      if (el) for (const [k, v] of Object.entries(place(i, p))) el.style.setProperty(k, v)
    })
  }
  const moveTo = (to: number) => {
    target.current = to
    setAt(mod(to))
    cancelAnimationFrame(frame.current)
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return paint(to)
    const from = pos.current
    const start = performance.now()
    const tick = (now: number) => {
      const t = Math.min(1, Math.max(0, (now - start) / MOVE_MS))
      paint(t === 1 ? to : from + (to - from) * (1 - (1 - t) ** 3))
      if (t < 1) frame.current = requestAnimationFrame(tick)
    }
    frame.current = requestAnimationFrame(tick)
  }
  useEffect(() => () => cancelAnimationFrame(frame.current), [])

  const onPointerDown = (e: PointerEvent<HTMLElement>) => {
    if (drag.current || e.button !== 0 || (e.target as Element).closest('.hero-arrow')) return
    // 좁은 화면은 배너가 한 장이라 배너 폭만큼, 넓은 화면은 가운데 박스 폭(60%)만큼 끌면 한 장
    const step = e.currentTarget.clientWidth * (matchMedia('(max-width: 1100px)').matches ? 1 : 0.6)
    drag.current = { id: e.pointerId, x: e.clientX, pos: 0, step, lastX: e.clientX, lastT: e.timeStamp, v: 0, on: false }
  }
  const onPointerMove = (e: PointerEvent<HTMLElement>) => {
    const g = drag.current
    if (!g || g.id !== e.pointerId) return
    if (!g.on) {
      if (e.pointerType === 'mouse' && e.buttons === 0) {
        drag.current = null // 배너 밖에서 버튼을 뗐다
        return
      }
      if (Math.abs(e.clientX - g.x) < DRAG_START) return
      cancelAnimationFrame(frame.current)
      e.currentTarget.setPointerCapture(e.pointerId)
      e.currentTarget.classList.add('dragging')
      g.on = true
      g.x = e.clientX
      g.pos = pos.current
    }
    const dt = e.timeStamp - g.lastT
    if (dt > 0) g.v = (e.clientX - g.lastX) / dt
    g.lastX = e.clientX
    g.lastT = e.timeStamp
    paint(g.pos - Math.max(-1, Math.min(1, (e.clientX - g.x) / g.step)))
  }
  const endDrag = (e: PointerEvent<HTMLElement>) => {
    const g = drag.current
    if (!g || g.id !== e.pointerId) return
    drag.current = null
    if (!g.on) return
    e.currentTarget.classList.remove('dragging')
    // 끈 뒤에 따라오는 click이 "관계도 그리기"를 누르지 않게 한다
    dragged.current = true
    setTimeout(() => (dragged.current = false))
    const moved = pos.current - g.pos
    // 멈췄다가 놓으면 속도는 없던 것으로 한다
    const fling = e.type === 'pointerup' && e.timeStamp - g.lastT < 80 ? -g.v : 0
    const p = pos.current
    if (moved > 0 && (moved > 0.15 || fling > 0.4) && fling > -0.4) moveTo(Math.ceil(p - 0.001))
    else if (moved < 0 && (moved < -0.15 || fling < -0.4) && fling < 0.4) moveTo(Math.floor(p + 0.001))
    else moveTo(Math.round(g.pos))
  }

  return (
    <section
      className="hero"
      aria-roledescription="carousel"
      aria-label="소개"
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={endDrag}
      onPointerCancel={endDrag}
      onDragStart={(e) => e.preventDefault()}
      onClickCapture={(e) => {
        if (dragged.current) e.stopPropagation()
      }}
    >
      {SLIDES.map((s, i) => (
        <div
          key={s.id}
          ref={(el) => {
            cards.current[i] = el
          }}
          className="hero-card"
          style={FIRST[i]}
          inert={i !== at}
        >
          {s.figure ? <img className="hero-figure" src={s.figure} alt="" /> : <HeroCast />}
          <div className="hero-text">
            <h2>
              {s.title[0]}
              <br />
              {s.title[1]}
            </h2>
            <p>
              {s.text[0]}
              <br />
              {s.text[1]}
            </p>
            <button type="button" className="hero-go" onClick={onStart}>
              관계도 그리기
            </button>
          </div>
          <span className="hero-count" aria-hidden="true">
            {i + 1} / {N}
          </span>
        </div>
      ))}
      <span className="vh" aria-live="polite" aria-atomic="true">
        배너 {at + 1} / {N}, {SLIDES[at].title.join(' ')}
      </span>
      <button type="button" className="hero-arrow prev" aria-label="이전 배너" onClick={() => moveTo(target.current - 1)}>
        <PrevIcon />
      </button>
      <button type="button" className="hero-arrow next" aria-label="다음 배너" onClick={() => moveTo(target.current + 1)}>
        <NextIcon />
      </button>
    </section>
  )
}
