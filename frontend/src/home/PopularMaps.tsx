import { useState } from 'react'
import { colorOf, type Mode } from '../palette'

/** 많이 복사된 관계도 한 장. 공유·복사(정책 5장)가 생기면 서버에서 받는다. */
export interface PopularMap {
  id: number
  workTitle: string
  snapshotName: string
  owner: string
  copies: number
  /** 미리보기 선 색 (관계 색 이름) */
  color: string
}

/** 다른 사람의 관계도에는 사진 대신 이름 첫 글자 (정책 2장) */
export const Initial = ({ name }: { name: string }) => (
  <span className="initial" aria-hidden="true">
    {name.trim().charAt(0)}
  </span>
)

/**
 * 이번 주 많이 복사된 관계도 (1~5위). 스포일러를 피하려고 미리보기는 눌러야 보인다 (정책 8장).
 * 아직 복사 기능이 없어서 FEATURES.popularMaps로 숨겨 둔다.
 */
export function PopularMaps({ items, mode }: { items: PopularMap[]; mode: Mode }) {
  const [open, setOpen] = useState<Set<number>>(new Set())
  if (items.length === 0) return null
  const toggle = (id: number) =>
    setOpen((s) => {
      const n = new Set(s)
      if (n.has(id)) n.delete(id)
      else n.add(id)
      return n
    })
  return (
    <section aria-labelledby="best-title" className="home-sec">
      <div className="sec-title">
        <h2 id="best-title">이번 주 많이 복사된 관계도</h2>
        <p>스포일러를 피하려고 관계도는 눌러야 보여요</p>
      </div>
      <ol className="best-list">
        {items.slice(0, 5).map((b, i) => {
          const shown = open.has(b.id)
          return (
            <li key={b.id} className={i === 0 ? 'top' : undefined}>
              <div className="rank">
                <span>{i + 1}</span>
                {i === 0 && <span className="badge accent">가장 많이 복사됨</span>}
              </div>
              <button type="button" className="peek" aria-expanded={shown} onClick={() => toggle(b.id)}>
                {shown ? (
                  <svg width="184" height="96" viewBox="0 0 184 96" role="img" aria-label="관계도 미리보기">
                    <path d="M60 26 Q92 10 124 26" fill="none" stroke={colorOf(b.color, mode)} strokeWidth="3" />
                    <path d="M40 40 Q52 66 72 72" fill="none" stroke={colorOf(null, mode)} strokeWidth="2" />
                    <rect x="6" y="14" width="56" height="24" rx="8" fill="var(--card)" stroke="var(--ink)" strokeWidth="1.5" />
                    <rect x="122" y="14" width="56" height="24" rx="8" fill="var(--card)" stroke="var(--line)" />
                    <rect x="64" y="62" width="56" height="24" rx="8" fill="var(--card)" stroke="var(--line)" />
                  </svg>
                ) : (
                  <span className="peek-closed">
                    <svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z" fill="none" stroke="currentColor" strokeWidth="1.8" />
                      <circle cx="12" cy="12" r="3" fill="none" stroke="currentColor" strokeWidth="1.8" />
                    </svg>
                    <b>눌러서 보기</b>
                    <span className="mute">{b.snapshotName}까지 내용</span>
                  </span>
                )}
              </button>
              <div className="map-title">{b.workTitle}</div>
              <div className="map-tags">
                <span className="pill">{b.snapshotName}</span>
                <span className="mute small owner">
                  <Initial name={b.owner} />
                  {b.owner}님
                </span>
              </div>
              <div className="mute small">
                복사 <b className="ink">{b.copies}</b>회
              </div>
            </li>
          )
        })}
      </ol>
    </section>
  )
}
