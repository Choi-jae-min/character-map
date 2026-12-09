import { useEffect, useState, type FormEvent } from 'react'
import { api, snapLabel } from '../api'
import { errText } from '../account/AuthCard'
import { loginPath, useSession } from '../account/session'
import { ETC } from '../genres'
import { SiteHeader } from '../home/SiteHeader'
import { Link, mapPath, navigate } from '../router'
import { useTheme } from '../theme'
import type { WorkPage as Page } from '../types'
import '../home/home.css'
import './work.css'

/**
 * 작품 페이지 (정책 6·8장): 이 작품의 전체 공개 관계도를 회차 순으로. 회차가 없는 관계도는 "회차 미표시"로 맨 뒤.
 * 관계도마다 시점 이름과 회차만 보여 준다 (인물·관계는 스포일러라 넣지 않음). 비회원도 본다.
 */
export function WorkPage({ workId }: { workId: number }) {
  const [mode, toggleTheme] = useTheme()
  const { user } = useSession()
  const [page, setPage] = useState<Page | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.workPage(workId).then(setPage, (e) => setError(errText(e)))
  }, [workId])

  const create = async () => {
    if (!user) return navigate(loginPath())
    setBusy(true)
    try {
      navigate(mapPath((await api.createMap(workId)).id))
    } catch (e) {
      setError(errText(e))
      setBusy(false)
    }
  }

  const known = page?.maps.filter((m) => m.episode != null) ?? []
  const unknown = page?.maps.filter((m) => m.episode == null) ?? []

  return (
    <div className="home">
      <SiteHeader mode={mode} onToggleTheme={toggleTheme} />
      <main className="home-main work-page">
        {error && (
          <p className="warn" role="alert">
            {error}
          </p>
        )}
        {page && (
          <>
            <div className="work-head">
              <div>
                <h2>{page.work.title}</h2>
                <span className="badge">{page.work.genre ?? ETC}</span>
              </div>
              <button type="button" className="primary" onClick={create} disabled={busy}>
                이 작품으로 새 관계도 만들기{!user && ' (로그인)'}
              </button>
            </div>
            {user?.admin && <AdminEdit page={page} onSaved={setPage} />}
            <section aria-labelledby="open-title" className="home-sec">
              <div className="sec-title">
                <h2 id="open-title">공개 관계도 {page.maps.length}개</h2>
                <p>회차 순이에요. 관계도를 열기 전에 몇 화까지의 내용인지 한 번 더 확인해요.</p>
              </div>
              {page.maps.length === 0 && <p className="mute">아직 전체 공개된 관계도가 없어요.</p>}
              <MapRows items={known} />
              {unknown.length > 0 && (
                <>
                  <h3 className="unknown-title">회차 미표시</h3>
                  <MapRows items={unknown} />
                </>
              )}
            </section>
          </>
        )}
      </main>
    </div>
  )
}

function MapRows({ items }: { items: Page['maps'] }) {
  if (items.length === 0) return null
  return (
    <ul className="work-rows">
      {items.map((m) => {
        const last = m.snapshots[m.snapshots.length - 1]
        return (
          <li key={m.mapId}>
            <Link to={mapPath(m.mapId, last?.id)}>
              <b className="map-title">{m.episode != null ? `${m.episode}화까지` : '회차 미표시'}</b>
              <span className="snap-pills">
                {m.snapshots.map((s) => (
                  <span key={s.id} className="pill">
                    {snapLabel(s)}
                  </span>
                ))}
              </span>
            </Link>
          </li>
        )
      })}
    </ul>
  )
}

/** 공용 작품 정보는 운영자만 고친다 (정책 6장). */
function AdminEdit({ page, onSaved }: { page: Page; onSaved: (p: Page) => void }) {
  const [title, setTitle] = useState(page.work.title)
  const [genre, setGenre] = useState(page.work.genre ?? '')
  const [msg, setMsg] = useState<string | null>(null)
  const save = async (e: FormEvent) => {
    e.preventDefault()
    try {
      const w = await api.renameWork(page.work.id, title.trim())
      const g = await api.setGenre(w.id, genre)
      onSaved({ ...page, work: g })
      setMsg('고쳤어요.')
    } catch (err) {
      setMsg(errText(err))
    }
  }
  return (
    <form className="admin-edit" onSubmit={save}>
      <b>운영자: 공용 작품 정보</b>
      <label>
        <span className="mute small">작품 이름</span>
        <input value={title} onChange={(e) => setTitle(e.target.value)} />
      </label>
      <label>
        <span className="mute small">장르</span>
        <input value={genre} maxLength={40} onChange={(e) => setGenre(e.target.value)} />
      </label>
      <button type="submit" className="primary" disabled={!title.trim()}>
        저장
      </button>
      {msg && <span role="status">{msg}</span>}
    </form>
  )
}
