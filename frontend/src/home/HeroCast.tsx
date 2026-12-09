import { useState } from 'react'

// 홈 첫 화면 장식 그림 (docs/DESIGN.md 14장). 세 인물 누끼를 겹치고 이름과 관계는 HTML 글자로 둔다.
// 그림은 이미지 생성 도구로 만든 가상 인물이다. 출처와 예외는 정책 2장과 cutout-provenance.json.
// 좌표는 docs/design/hero-exploration/layered-hero.html 시안 값이고 home.css에 있다.
type Cast = { id: string; h640: number; sizes: string; priority: 'high' | 'auto' }
const DIR = '/hero/characters'
const VERSION = 'v1'
// 뒤에서 앞 순서: 카엘(왼쪽 뒤), 레아(오른쪽 뒤), 이서하(가운데 앞)
const CAST: Cast[] = [
  { id: 'kael', h640: 960, sizes: '(max-width: 350px) 175px, (max-width: 640px) 198px, 285px', priority: 'auto' },
  { id: 'lea', h640: 960, sizes: '(max-width: 350px) 169px, (max-width: 640px) 187px, 274px', priority: 'auto' },
  { id: 'seoha', h640: 896, sizes: '(max-width: 350px) 210px, (max-width: 640px) 235px, 326px', priority: 'high' },
]

const srcSet = (id: string, ext: string) =>
  [320, 640].map((w) => `${DIR}/${id}-${VERSION}-${w}.${ext} ${w}w`).join(', ')

export function HeroCast() {
  // 그림을 못 불러오면 깨진 그림 대신 숨기고 이름·관계 글자만 남긴다.
  const [broken, setBroken] = useState<string[]>([])
  return (
    <figure
      className="cast-hero"
      aria-label="직접 지어낸 예시 인물: 가운데 이서하, 왼쪽 카엘, 오른쪽 레아. 카엘은 이서하를 짝사랑하고, 레아와 이서하는 비밀 연인이에요."
    >
      <div className="cast-orbit" aria-hidden="true" />
      <span className="cast-kicker">{broken.length ? '이서하 · 카엘 · 레아' : '세 사람, 서로 다른 마음'}</span>
      {CAST.filter((c) => !broken.includes(c.id)).map((c) => (
        <picture key={c.id}>
          <source type="image/webp" srcSet={srcSet(c.id, 'webp')} sizes={c.sizes} />
          <img
            className={`cast-img ${c.id}`}
            src={`${DIR}/${c.id}-${VERSION}-640.png`}
            srcSet={srcSet(c.id, 'png')}
            sizes={c.sizes}
            alt=""
            width={640}
            height={c.h640}
            loading="eager"
            decoding="async"
            fetchPriority={c.priority}
            onError={() => setBroken((b) => [...b, c.id])}
          />
        </picture>
      ))}
      <span className="cast-name name-kael">카엘</span>
      <span className="cast-name name-lea">레아</span>
      <span className="cast-name name-seoha">
        이서하 <small>아카데미 · 주인공</small>
      </span>
      <figcaption>
        <span className="cast-rel">카엘 → 이서하 · 짝사랑</span>
        <span className="cast-rel secret">레아 ↔ 이서하 · 비밀 연인</span>
        <small>직접 지어낸 예시 · 1부 끝 기준</small>
      </figcaption>
    </figure>
  )
}
