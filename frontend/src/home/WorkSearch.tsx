import { useEffect, useRef, useState, type FormEvent, type RefObject } from 'react'
import { api, createWorkAndMap, openWork } from '../api'
import { ETC, genreOptions } from '../genres'
import { Link, mapPath, navigate } from '../router'
import type { WorkSummary } from '../types'

interface Props {
  works: WorkSummary[]
  inputRef: RefObject<HTMLInputElement | null>
}

/**
 * 작품 검색 (정책 11장). 있는 작품을 먼저 고르고, 같은 이름의 작품이 없을 때만 새로 만든다.
 * 작품 페이지(6장)가 아직 없어서 작품을 누르면 그 작품의 관계도(없으면 새로 만듦)로 간다.
 */
export function WorkSearch({ works, inputRef }: Props) {
  const [q, setQ] = useState('')
  const [hits, setHits] = useState<WorkSummary[]>([])
  const [genre, setGenre] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const seq = useRef(0)
  const key = q.trim()

  useEffect(() => {
    if (!key) {
      setHits([])
      return
    }
    const n = ++seq.current
    const t = setTimeout(async () => {
      try {
        const list = await api.works(key)
        if (n === seq.current) setHits(list)
      } catch {
        if (n === seq.current) setError('작품을 찾지 못했어요. 서버가 켜져 있는지 확인해 주세요.')
      }
    }, 150)
    return () => clearTimeout(t)
  }, [key])

  const exact = hits.find((w) => w.title.trim().toLowerCase() === key.toLowerCase())
  const submit = (e: FormEvent) => {
    e.preventDefault()
    // 같은 이름의 작품이 있으면 그 작품으로, 결과가 하나뿐이면 그 작품으로
    const pick = exact ?? (hits.length === 1 ? hits[0] : null)
    if (pick) go(pick)
  }
  const go = async (w: WorkSummary) => {
    try {
      navigate(mapPath(await openWork(w)))
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    }
  }
  const create = async () => {
    if (!key || busy) return
    setBusy(true)
    setError(null)
    try {
      navigate(mapPath(await createWorkAndMap(key, genre)))
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
      setBusy(false)
    }
  }

  return (
    <div className="work-search">
      <form role="search" onSubmit={submit} className="search-row">
        <label htmlFor="work-q" className="vh">
          작품 이름
        </label>
        <div className="search-box">
          <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="11" cy="11" r="6.5" fill="none" stroke="currentColor" strokeWidth="1.8" />
            <path d="M16 16l4.5 4.5" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
          </svg>
          <input
            id="work-q"
            ref={inputRef}
            type="search"
            autoComplete="off"
            value={q}
            onChange={(e) => {
              setQ(e.target.value)
              setError(null)
            }}
            placeholder="작품 이름으로 찾기"
          />
        </div>
        <button type="submit" className="primary search-go">
          찾기
        </button>
      </form>
      {key && (
        <ul className="search-hits" aria-label="검색 결과">
          {hits.map((w) => (
            <li key={w.id}>
              <Link to={w.mapId ? mapPath(w.mapId) : '#'} className="hit" onClick={(e) => (e.preventDefault(), go(w))}>
                <b>{w.title}</b>
                <span className="mute small">{w.genre ?? ETC}</span>
                <span className="mute small push">관계도 {w.mapCount}개</span>
              </Link>
            </li>
          ))}
          {hits.length === 0 && <li className="mute small hit-empty">"{key}" 작품이 아직 없어요.</li>}
          {!exact && (
            <li className="hit-new">
              <label className="vh" htmlFor="new-genre">
                장르 (선택)
              </label>
              <input
                id="new-genre"
                list="home-genres"
                maxLength={40}
                placeholder="장르 (선택)"
                value={genre}
                onChange={(e) => setGenre(e.target.value)}
              />
              <datalist id="home-genres">
                {genreOptions(works).map((g) => (
                  <option key={g} value={g} />
                ))}
              </datalist>
              <button type="button" onClick={create} disabled={busy}>
                + "{key}"(으)로 새 작품 만들기
              </button>
            </li>
          )}
        </ul>
      )}
      {error && (
        <p className="warn" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}
