import { useMemo, useState } from 'react'
import { ETC } from '../genres'
import { Link, workPath } from '../router'
import type { WorkSummary } from '../types'
import { Cover } from './Cover'

const ALL = '전체'

/**
 * 작품 둘러보기: 장르 선택 + 기본 표지 격자. 장르가 없는 작품은 "기타"로 묶는다.
 * 작품을 누르면 작품 페이지(정책 6장)로 간다.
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
      <ul className="poster-grid">
        {shown.map((w) => (
          <li key={w.id}>
            <Link to={workPath(w.id)} className="poster">
              <Cover workId={w.id} />
              <b>{w.title}</b>
              <span className="mute small">
                {w.genre ?? ETC} · {w.mapCount ? `공개 관계도 ${w.mapCount}개` : '공개 관계도 없음'}
              </span>
            </Link>
          </li>
        ))}
      </ul>
      {works && shown.length === 0 && <p className="mute small rows-empty">아직 작품이 없어요. 위에서 작품을 찾아 새로 만들어 보세요.</p>}
      {error && <p className="warn rows-empty">작품 목록을 불러오지 못했어요.</p>}
    </section>
  )
}
