import { useState } from 'react'

// 홈 첫 화면 장식 그림 (docs/DESIGN.md 14장). 세 인물 누끼를 겹친다. 이름표는 두지 않는다.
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
  // 그림을 못 불러오면 깨진 그림 대신 숨긴다.
  const [broken, setBroken] = useState<string[]>([])
  return (
    <figure
      className="cast-hero"
      aria-label="직접 지어낸 예시 인물 세 사람: 가운데 이서하, 왼쪽 카엘, 오른쪽 레아."
    >
      {/* 양옆·아래 끝이 칼로 자른 듯 보이지 않게 그림 층만 흐리게 사라지게 한다 (home.css .cast-stage) */}
      <div className="cast-stage">
        <div className="cast-orbit" aria-hidden="true" />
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
      </div>
      <figcaption>
        <small>직접 지어낸 예시 인물</small>
      </figcaption>
    </figure>
  )
}
