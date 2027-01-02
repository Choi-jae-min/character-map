import { useEffect, useState } from 'react'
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
 * 작품 주인·공동작업자에게만 이름·장르 고치기 칸이 보인다 (canEdit). 남의 작품으로 새 관계도를 만들면 내 작품이 따로 생긴다.
 */
export function WorkPage({ workId }: { workId: number }) {
  const [mode, toggleTheme] = useTheme()
  const { user } = useSession()
  const [page, setPage] = useState<Page | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [editing, setEditing] = useState<{ title: string; genre: string } | null>(null)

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

  const save = async () => {
    if (!page || !editing) return
    setBusy(true)
    setError(null)
    try {
      const work = await api.updateWork(workId, editing.title, editing.genre)
      setPage({ ...page, work })
      setEditing(null)
    } catch (e) {
      setError(errText(e))
    } finally {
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
              {editing ? (
                <form
                  className="work-edit"
                  onSubmit={(e) => {
                    e.preventDefault()
                    void save()
                  }}
                >
                  <label>
                    <span className="mute small">작품 이름</span>
                    <input
                      value={editing.title}
                      maxLength={255}
                      required
                      onChange={(e) => setEditing({ ...editing, title: e.target.value })}
                    />
                  </label>
                  <label>
                    <span className="mute small">장르 (비우면 {ETC})</span>
                    <input
                      value={editing.genre}
                      maxLength={40}
                      onChange={(e) => setEditing({ ...editing, genre: e.target.value })}
                    />
                  </label>
                  <button type="submit" className="primary" disabled={busy || !editing.title.trim()}>
                    저장
                  </button>
                  <button type="button" className="ghost" onClick={() => setEditing(null)} disabled={busy}>
                    취소
                  </button>
                </form>
              ) : (
                <div>
                  <h2>{page.work.title}</h2>
                  <span className="badge">{page.work.genre ?? ETC}</span>
                  {page.canEdit && (
                    <button
                      type="button"
                      className="ghost"
                      onClick={() => setEditing({ title: page.work.title, genre: page.work.genre ?? '' })}
                    >
                      작품 정보 고치기
                    </button>
                  )}
                </div>
              )}
              {!user?.admin && (
                <button
                  type="button"
                  className="primary"
                  onClick={create}
                  disabled={busy}
                  title="내 작품이 아니면 같은 이름·장르의 내 작품이 따로 만들어져요"
                >
                  이 작품으로 새 관계도 만들기{!user && ' (로그인)'}
                </button>
              )}
            </div>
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
