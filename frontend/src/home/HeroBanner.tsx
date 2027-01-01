import { useState } from 'react'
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

const Arrow = ({ d }: { d: string }) => (
  <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
    <path d={d} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
  </svg>
)

/** 홈 큰 배너 3장 (디자인 14장). 저절로 넘어가지 않고, 화살표로만 넘긴다. */
export function HeroBanner({ onStart }: Props) {
  const [at, setAt] = useState(0)
  const n = SLIDES.length
  const go = (step: number) => setAt((i) => (i + step + n) % n)
  const slide = SLIDES[at]
  const peek = (i: number, side: 'prev' | 'next') => {
    const s = SLIDES[(i + n) % n]
    return (
      <div className={`hero-peek ${side}`} style={{ background: s.color }} aria-hidden="true">
        {s.figure ? <img src={s.figure} alt="" /> : <img className="full" src="/hero/characters/seoha-v1-640.webp" alt="" />}
      </div>
    )
  }
  return (
    <section className="hero" aria-roledescription="carousel" aria-label="소개">
      {peek(at - 1, 'prev')}
      {peek(at + 1, 'next')}
      <div className="hero-card" style={{ background: slide.color }}>
        {slide.figure ? <img className="hero-figure" src={slide.figure} alt="" /> : <HeroCast />}
        <div className="hero-text" aria-live="polite">
          <h2>
            {slide.title[0]}
            <br />
            {slide.title[1]}
          </h2>
          <p>
            {slide.text[0]}
            <br />
            {slide.text[1]}
          </p>
          <button type="button" className="hero-go" onClick={onStart}>
            관계도 그리기
          </button>
        </div>
        <span className="hero-count">
          <span className="vh">배너 </span>
          {at + 1} / {n}
        </span>
      </div>
      <button type="button" className="hero-arrow prev" aria-label="이전 배너" onClick={() => go(-1)}>
        <Arrow d="M15 5l-7 7 7 7" />
      </button>
      <button type="button" className="hero-arrow next" aria-label="다음 배너" onClick={() => go(1)}>
        <Arrow d="M9 5l7 7-7 7" />
      </button>
    </section>
  )
}
