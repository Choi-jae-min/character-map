import { useState } from 'react'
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

type Dir = 'next' | 'prev'

/** 홈 큰 배너 3장 (디자인 14장). 저절로 넘어가지 않고, 화살표로만 넘긴다.
    세 장을 모두 깔아 두고 보일 장만 고르니, 넘길 때 그림을 다시 그리느라 깜빡이지 않는다. */
export function HeroBanner({ onStart }: Props) {
  // dir은 마지막으로 넘긴 방향. 처음엔 null이라 움직이지 않는다.
  const [{ at, dir }, setView] = useState<{ at: number; dir: Dir | null }>({ at: 0, dir: null })
  const n = SLIDES.length
  const wrap = (i: number) => (i + n) % n
  const go = (to: Dir) => setView((v) => ({ at: wrap(v.at + (to === 'next' ? 1 : -1)), dir: to }))
  const slide = SLIDES[at]

  /** 한 칸에서 지금 보일 장은 들어오고, 방금 보이던 장은 같은 방향으로 나간다 */
  const motion = (i: number, shown: number) => {
    if (i === shown) return dir ? `on enter-${dir}` : 'on'
    if (dir && i === wrap(shown + (dir === 'next' ? -1 : 1))) return `leave-${dir}`
    return ''
  }

  const peek = (shown: number, side: Dir) => (
    <div className={`hero-peek ${side}`} aria-hidden="true">
      {SLIDES.map((s, i) => (
        <div key={s.id} className={`hero-slide ${motion(i, shown)}`} style={{ background: s.color }}>
          {s.figure ? <img src={s.figure} alt="" /> : <img className="full" src="/hero/characters/seoha-v1-640.webp" alt="" />}
        </div>
      ))}
    </div>
  )
  return (
    <section className="hero" aria-roledescription="carousel" aria-label="소개">
      {peek(wrap(at - 1), 'prev')}
      {peek(wrap(at + 1), 'next')}
      <div className="hero-card">
        {SLIDES.map((s, i) => (
          <div key={s.id} className={`hero-slide ${motion(i, at)}`} style={{ background: s.color }} inert={i !== at}>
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
          </div>
        ))}
        <span className="hero-count" aria-live="polite" aria-atomic="true">
          <span className="vh">배너 </span>
          {at + 1} / {n}
          <span className="vh">, {slide.title.join(' ')}</span>
        </span>
      </div>
      <button type="button" className="hero-arrow prev" aria-label="이전 배너" onClick={() => go('prev')}>
        <PrevIcon />
      </button>
      <button type="button" className="hero-arrow next" aria-label="다음 배너" onClick={() => go('next')}>
        <NextIcon />
      </button>
    </section>
  )
}
