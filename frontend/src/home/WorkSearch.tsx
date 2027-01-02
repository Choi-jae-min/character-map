import { CloseIcon, PlusIcon, SearchIcon } from '../components/icons'
import { useEffect, useRef, useState, type FormEvent, type RefObject } from 'react'
import { api, createWorkAndMap } from '../api'
import { ETC, genreOptions } from '../genres'
import { Link, mapPath, navigate, workPath } from '../router'
import { loginPath, useSession } from '../account/session'
import type { WorkSummary } from '../types'

interface Props {
  works: WorkSummary[]
  inputRef: RefObject<HTMLInputElement | null>
}

/**
 * 작품 검색 (정책 11장). 작품을 누르면 작품 페이지(6장)로 간다.
 * 새 작품 만들기는 늘 열려 있다: 같은 이름이 있어도 고르라고 하지 않고, 만들 때마다 따로인 작품이 된다 (2026-12-10 결정).
 * 만들기는 회원만 (비회원은 로그인 뒤 돌아옴). 운영자 계정은 내용을 만들지 않아서 만들기 칸이 없다.
 */
export function WorkSearch({ works, inputRef }: Props) {
  const { user } = useSession()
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

  // 찾기 버튼·엔터는 목록만 보여 준다. 이름이 같다고 있는 작품으로 데려가지 않는다.
  const submit = (e: FormEvent) => e.preventDefault()
  const create = async () => {
    if (!key || busy) return
    if (!user) return navigate(loginPath('/'))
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
          <SearchIcon />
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
          {q && (
            <button type="button" className="search-clear" aria-label="검색어 지우기" onClick={() => (setQ(''), inputRef.current?.focus())}>
              <CloseIcon />
            </button>
          )}
        </div>
        <button type="submit" className="primary search-go">
          찾기
        </button>
      </form>
      {key && (
        <ul className="search-hits" aria-label="검색 결과">
          {hits.map((w) => (
            <li key={w.id}>
              <Link to={workPath(w.id)} className="hit">
                <b>{w.title}</b>
                <span className="mute small">{w.genre ?? ETC}</span>
                <span className="mute small push">공개 관계도 {w.mapCount}개</span>
              </Link>
            </li>
          ))}
          {hits.length === 0 && <li className="mute small hit-empty">"{key}" 작품이 아직 없어요.</li>}
          {!user?.admin && (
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
                <PlusIcon />"{key}"(으)로 새 작품 만들기{!user && ' (로그인 필요)'}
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
