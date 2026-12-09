import { useMemo, useState } from 'react'
import { ETC } from '../genres'
import { Link, mapPath } from '../router'
import type { WorkSummary } from '../types'

const ALL = '전체'

/**
 * 작품 둘러보기: 장르 선택 + 작품 줄 목록. 장르가 없는 작품은 "기타"로 묶는다.
 * 작품 페이지(정책 6장)가 아직 없어서 작품을 누르면 그 작품의 관계도로 간다.
 */
export function BrowseWorks({ works, error }: { works: WorkSummary[] | null; error: boolean }) {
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
      <ul className="work-rows">
        {shown.filter((w) => w.mapId).map((w) => (
          <li key={w.id}>
            <Link to={mapPath(w.mapId!)}>
              <b className="map-title">{w.title}</b>
              <span className="badge">{w.genre ?? ETC}</span>
              {w.latestSnapshot && <span className="pill push">최근 {w.latestSnapshot}</span>}
              <span className={`mute small count${w.latestSnapshot ? '' : ' push'}`}>관계도 {w.mapCount}개</span>
            </Link>
          </li>
        ))}
        {works && shown.length === 0 && (
          <li className="mute small rows-empty">아직 작품이 없어요. 위에서 작품을 찾아 새로 만들어 보세요.</li>
        )}
        {error && <li className="warn rows-empty">작품 목록을 불러오지 못했어요.</li>}
      </ul>
    </section>
  )
}
