import type React from 'react'
import { colorOf, PLAIN, type Mode } from '../palette'

// 랜딩 기능 소개 4칸. 칸마다 그 기능이 실제로 어떻게 보이는지 작은 그림을 같이 둔다.
export function Features({ mode }: { mode: Mode }) {
  const pink = colorOf('pink', mode)
  const red = colorOf('red', mode)
  const plain = PLAIN[mode]
  return (
    <section className="l-feats" aria-label="Castmap으로 할 수 있는 것">
      <article style={{ '--c': colorOf('blue', mode) } as React.CSSProperties}>
        <div className="f-pic f-write" aria-hidden="true">
          <div className="f-input">
            카엘 → 이서하 : <b>짝사랑</b>
          </div>
          <svg viewBox="0 0 240 64" className="f-mini">
            <path d="M70 32 Q120 8 170 32" fill="none" stroke={pink} strokeWidth="3" markerEnd="url(#f-arrow)" />
            <defs>
              <marker id="f-arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="5" markerHeight="5" orient="auto">
                <path d="M0 0L10 5L0 10z" fill={pink} />
              </marker>
            </defs>
          </svg>
          <span className="f-card l">카엘</span>
          <span className="f-card r">이서하</span>
        </div>
        <h2>적는 대로 그려져요</h2>
        <p>"카엘 → 이서하 : 짝사랑"처럼 한 줄씩 적으면 인물 카드와 선이 알아서 자리를 잡아요.</p>
      </article>

      <article style={{ '--c': colorOf('pink', mode) } as React.CSSProperties}>
        <div className="f-pic f-star" aria-hidden="true">
          {[
            { l: '짝사랑', c: pink, w: 3, star: true },
            { l: '원수', c: red, w: 3, star: true },
            { l: '친구', c: plain, w: 2, star: false },
            { l: '남매', c: plain, w: 2, star: false },
          ].map((r) => (
            <div key={r.l} className="f-row">
              <span className={`f-star-i${r.star ? ' on' : ''}`}>★</span>
              <i style={{ background: r.c, height: r.w }} />
              <span className="f-tag" style={{ borderColor: r.c }}>
                <em style={{ background: r.c }} />
                {r.l}
              </span>
            </div>
          ))}
        </div>
        <h2>중요한 관계만 색으로</h2>
        <p>별표를 친 관계만 색을 입히고 나머지는 회색으로 둬서, 인물이 많아도 큰 줄기가 먼저 보여요.</p>
      </article>

      <article style={{ '--c': colorOf('purple', mode) } as React.CSSProperties}>
        <div className="f-pic f-snaps" aria-hidden="true">
          <span className="f-snap s1">1부 중반 · 40화</span>
          <span className="f-snap s2">1부 끝 · 82화</span>
          <span className="f-snap s3">
            2부 끝 · 160화 <small>새 시점</small>
          </span>
        </div>
        <h2>시점마다 따로 남겨요</h2>
        <p>새 시점은 앞 시점을 복사해서 시작해요. 바뀐 관계만 고치면 이전 시점의 관계도는 그대로 남아요.</p>
      </article>

      <article style={{ '--c': colorOf('teal', mode) } as React.CSSProperties}>
        <div className="f-pic f-export" aria-hidden="true">
          <div className="f-sheet">
            <svg viewBox="0 0 200 70" className="f-sheet-map">
              <path d="M50 22 Q100 4 150 22" fill="none" stroke={pink} strokeWidth="2.5" />
              <path d="M50 48 Q100 64 150 48" fill="none" stroke={plain} strokeWidth="2" />
              <rect x="18" y="26" width="52" height="18" rx="6" className="f-node" />
              <rect x="130" y="26" width="52" height="18" rx="6" className="f-node" />
            </svg>
            <div className="f-sheet-foot">
              <b>몰락 영애의 서기관 일지</b>
              <span>1부 끝 기준</span>
            </div>
          </div>
        </div>
        <h2>이미지로 저장해 공유</h2>
        <p>작품 이름과 시점이 적힌 이미지로 저장해서 리뷰나 커뮤니티 글에 붙일 수 있어요.</p>
      </article>
    </section>
  )
}
