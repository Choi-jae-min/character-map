import { useMemo, useState } from 'react'
import { MapThumb } from '../components/MapThumb'
import { ETC } from '../genres'
import type { Mode } from '../palette'
import { Link, workPath } from '../router'
import type { WorkSummary } from '../types'

const ALL = '전체'

/**
 * 작품 둘러보기: 장르 선택 + 작품 카드 격자 (썸네일은 공개 관계도의 이름 없는 모양, 정책 8장). 장르가 없는 작품은 "기타"로 묶는다.
 * 작품을 누르면 작품 페이지(정책 6장)로 간다.
 */
export function BrowseWorks({ works, error, mode }: { works: WorkSummary[] | null; error: boolean; mode: Mode }) {
  const [genre, setGenre] = useState(ALL)
  const genres = useMemo(() => {
    const named = [...new Set((works ?? []).map((w) => w.genre).filter((g): g is string => !!g))].sort((a, b) => a.localeCompare(b, 'ko'))
    const hasEtc = (works ?? []).some((w) => !w.genre)
    return [ALL, ...named.filter((g) => g !== ETC), ...(hasEtc || named.includes(ETC) ? [ETC] : [])]
  }, [works])
  const shown = (works ?? []).filter((w) => genre === ALL || (w.genre ?? ETC) === genre)

  return (
    <section id="browse" aria-labelledby="browse-title" className="home-sec browse">
      <div className="sec-title">
        <h2 id="browse-title">작품 둘러보기</h2>
        <p>장르별로 작품을 모아 보여 드려요</p>
      </div>
      {genres.length > 1 && (
        <div role="group" aria-label="장르" className="segment">
          {genres.map((g) => (
            <button key={g} type="button" aria-pressed={g === genre} onClick={() => setGenre(g)}>
              {g}
            </button>
          ))}
        </div>
      )}
      <ul className="work-grid">
        {shown.map((w) => (
          <li key={w.id}>
            <Link to={workPath(w.id)} className="map-card">
              <MapThumb thumb={w.thumb} mode={mode} emptyText="아직 공개 관계도가 없어요" />
              <div className="map-card-body">
                <div className="map-title">{w.title}</div>
                <div className="map-tags">
                  <span className="badge">{w.genre ?? ETC}</span>
                  <span className="mute small">공개 관계도 {w.mapCount}개</span>
                </div>
              </div>
            </Link>
          </li>
        ))}
      </ul>
      {works && shown.length === 0 && <p className="mute small rows-empty">아직 작품이 없어요. 위에서 작품을 찾아 새로 만들어 보세요.</p>}
      {error && <p className="warn rows-empty">작품 목록을 불러오지 못했어요.</p>}
    </section>
  )
}
