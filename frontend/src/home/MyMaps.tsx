import { useRef, useState } from 'react'
import { MapThumb } from '../components/MapThumb'
import type { Mode } from '../palette'
import { Link, mapPath } from '../router'
import { snapLabel } from '../api'
import type { HomeData, MyMap } from '../types'

const VIS: Record<MyMap['visibility'], string> = { private: '비공개', public: '전체 공개' }

/** "오늘 15:02" · "어제" · "12월 2일" */
export function whenText(iso: string, now = new Date()) {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  const day = (x: Date) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime()
  const diff = Math.round((day(now) - day(d)) / 86_400_000)
  if (diff === 0) return `오늘 ${d.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit', hour12: false })}`
  if (diff === 1) return '어제'
  if (d.getFullYear() !== now.getFullYear()) return `${d.getFullYear()}년 ${d.getMonth() + 1}월 ${d.getDate()}일`
  return `${d.getMonth() + 1}월 ${d.getDate()}일`
}

/** 내 관계도 (정책 11장): 큰 숫자 3개, 가로로 넘기는 카드, 진행 막대, 새 관계도 카드. onNew가 없으면(운영자) 새 관계도 카드를 숨긴다. */
export function MyMaps({ data, mode, onNew }: { data: HomeData | null; mode: Mode; onNew?: () => void }) {
  const row = useRef<HTMLDivElement>(null)
  const [bar, setBar] = useState(0)
  const onScroll = () => {
    const el = row.current
    if (!el) return
    const max = el.scrollWidth - el.clientWidth
    // 막대 폭 34%가 끝까지 가려면 자기 폭의 194%만큼 움직인다
    setBar(max > 0 ? (el.scrollLeft / max) * 194 : 0)
  }
  const stats = [
    { label: '그린 인물', n: data?.stats.people, unit: '명' },
    { label: '적은 관계', n: data?.stats.relations, unit: '개' },
    { label: '작품', n: data?.stats.works, unit: '개' },
  ]
  return (
    <section id="mine" aria-labelledby="mine-title" className="home-sec">
      <div className="sec-title">
        <h2 id="mine-title">내 관계도</h2>
        <p>최근에 고친 관계도부터 보여 드려요</p>
      </div>
      <dl className="stats">
        {stats.map((s) => (
          <div key={s.label}>
            <dt>{s.label}</dt>
            <dd>
              {s.n ?? '–'}
              <span>{s.unit}</span>
            </dd>
          </div>
        ))}
      </dl>
      {/* 데이터가 온 뒤에 그린다. 먼저 그리면 스크롤 맞춤이 "새 관계도" 카드에 붙어서 목록 끝으로 밀린다 */}
      {data && (
        <div className="map-row" ref={row} onScroll={onScroll}>
          {data.maps.map((m) => (
            <Link key={m.mapId} to={mapPath(m.mapId, m.snapshotId)} className="map-card">
              <MapThumb thumb={m.thumb} mode={mode} />
              <div className="map-card-body">
                <div className="map-title">{m.title}</div>
                <div className="map-tags">
                  <span className="pill">{snapLabel({ name: m.snapshotName, episode: m.episode })}</span>
                  <span className="badge">{m.hidden ? '신고로 내려감' : (VIS[m.visibility] ?? VIS.private)}</span>
                </div>
                <div className="mute small">
                  인물 {m.people}명 · 관계 {m.relations}개 · {whenText(m.updatedAt)}
                </div>
              </div>
            </Link>
          ))}
          {onNew && (
            <button type="button" className="map-card map-new" onClick={onNew}>
              <span className="plus" aria-hidden="true">
                <svg width="20" height="20" viewBox="0 0 24 24">
                  <path d="M12 5v14M5 12h14" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
                </svg>
              </span>
              <b>새 관계도</b>
              <span className="small">작품을 찾는 것부터 시작해요</span>
            </button>
          )}
        </div>
      )}
      <div className="row-bar" aria-hidden="true">
        <div style={{ transform: `translateX(${bar}%)` }} />
      </div>
    </section>
  )
}
