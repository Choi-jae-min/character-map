import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { Mode } from '../palette'
import type { MapDetail, SnapshotInfo } from '../types'
import { snapLabel } from '../api'
import { Link, workPath } from '../router'
import { AccountButton } from '../account/AccountButton'
import { ChevronIcon, DownloadIcon, MoonIcon, SunIcon } from './icons'

interface Props {
  work: MapDetail | null
  snap: SnapshotInfo | null
  saveText: string
  saveError: boolean
  /** 지금 같이 보고 있는 다른 멤버 */
  others?: string[]
  mode: Mode
  onToggleTheme: () => void
  /** 멤버(작성자·공동작업자)만 고친다. 아니면 시점 고르기만 (정책 5장). */
  canEdit: boolean
  onSwitch: (id: number) => void
  onNewSnapshot: (name: string, episode: number | null) => void
  onRenameSnapshot: (name: string, episode: number | null) => void
  onShare: () => void
  onExport: () => void
  exporting: boolean
}

export function Header(p: Props) {
  return (
    <header>
      <h1>
        <Link to="/" className="home-link" title="홈으로">
          등장인물 관계도
        </Link>
      </h1>
      {p.work && (
        <div className="work">
          {/* 공용 작품 정보는 운영자만 고쳐서(정책 6장) 여기선 작품 페이지로 가는 링크만 */}
          <Link to={workPath(p.work.workId)} className="work-title" title="작품 페이지로">
            {p.work.title}
          </Link>
        </div>
      )}
      {p.work && p.snap && <SnapshotPicker {...p} work={p.work} snap={p.snap} />}
      {p.canEdit ? (
        <span className={`save${p.saveError ? ' error' : ''}`} role="status">
          {p.saveText}
        </span>
      ) : (
        p.work && <span className="save">읽기 전용 · {p.work.owner}님의 관계도</span>
      )}
      {p.others && p.others.length > 0 && <Presence names={p.others} />}
      <div className="head-actions">
        <button
          type="button"
          className="square"
          onClick={p.onToggleTheme}
          aria-label={p.mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'}
          title={p.mode === 'dark' ? '밝은 모드로 바꾸기' : '어두운 모드로 바꾸기'}
        >
          {p.mode === 'dark' ? <SunIcon /> : <MoonIcon />}
        </button>
        {p.canEdit && (
          <button type="button" className="ghost" onClick={p.onShare}>
            공유
          </button>
        )}
        <button type="button" className="primary" onClick={p.onExport} disabled={p.exporting || !p.snap}>
          <DownloadIcon />
          {p.exporting ? '저장 중…' : '이미지로 저장'}
        </button>
        <AccountButton />
      </div>
    </header>
  )
}

/** 펼친 메뉴를 바깥 누르기·Esc로 닫는다. */
function useMenu() {
  const [open, setOpen] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const close = (e: MouseEvent) => !box.current?.contains(e.target as Node) && setOpen(false)
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', close)
    document.addEventListener('keydown', esc)
    return () => {
      document.removeEventListener('mousedown', close)
      document.removeEventListener('keydown', esc)
    }
  }, [open])
  return { open, setOpen, box }
}

/** 회차 칸 글자 → 숫자. 비었거나 숫자가 아니면 null. */
const toEpisode = (v: string) => (/^\d{1,6}$/.test(v.trim()) ? Number(v.trim()) : null)

function SnapshotPicker(p: Props & { work: MapDetail; snap: SnapshotInfo }) {
  const { open, setOpen, box } = useMenu()
  const [newName, setNewName] = useState('')
  const [newEp, setNewEp] = useState('')
  const [name, setName] = useState(p.snap.name)
  const [ep, setEp] = useState(p.snap.episode?.toString() ?? '')
  useEffect(() => {
    setName(p.snap.name)
    setEp(p.snap.episode?.toString() ?? '')
  }, [p.snap])
  const create = (e: FormEvent) => {
    e.preventDefault()
    if (!newName.trim()) return
    p.onNewSnapshot(newName.trim(), toEpisode(newEp))
    setNewName('')
    setNewEp('')
    setOpen(false)
  }
  const saveCurrent = () => {
    const n = name.trim()
    const e = toEpisode(ep)
    if (!n || (n === p.snap.name && e === p.snap.episode)) return
    p.onRenameSnapshot(n, e)
  }
  return (
    <div className="snap" ref={box}>
      <button type="button" className="pill" aria-expanded={open} aria-haspopup="true" onClick={() => setOpen(!open)}>
        {snapLabel(p.snap)} <ChevronIcon size={16} />
      </button>
      {open && (
        <div className="snap-menu">
          <ul>
            {p.work.snapshots.map((s) => (
              <li key={s.id}>
                <button type="button" aria-current={s.id === p.snap.id} onClick={() => (p.onSwitch(s.id), setOpen(false))}>
                  {s.name}
                  {s.episode != null && <span className="mute small"> · {s.episode}화까지</span>}
                </button>
              </li>
            ))}
          </ul>
          {p.canEdit && (
            <>
              <label className="field">
                <span className="mute small">지금 시점 이름</span>
                <input value={name} onChange={(e) => setName(e.target.value)} onBlur={saveCurrent} onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()} />
              </label>
              <label className="field">
                <span className="mute small">몇 화까지 (선택)</span>
                <input
                  inputMode="numeric"
                  placeholder="예: 120"
                  value={ep}
                  onChange={(e) => setEp(e.target.value.replace(/\D/g, ''))}
                  onBlur={saveCurrent}
                  onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
                />
              </label>
              <form onSubmit={create} className="field">
                <label>
                  <span className="mute small">새 시점 (지금 시점의 관계·위치·색을 복사해요)</span>
                  <input placeholder="예: 100화 기준" value={newName} onChange={(e) => setNewName(e.target.value)} />
                </label>
                <label>
                  <span className="mute small">몇 화까지 (선택)</span>
                  <input inputMode="numeric" placeholder="예: 100" value={newEp} onChange={(e) => setNewEp(e.target.value.replace(/\D/g, ''))} />
                </label>
                <button type="submit" className="primary" disabled={!newName.trim()}>
                  새 시점 만들기
                </button>
              </form>
            </>
          )}
        </div>
      )}
    </div>
  )
}

/** 함께 편집 중인 사람: 이름 첫 글자 동그라미, 3명까지 (DESIGN 9장) */
function Presence({ names }: { names: string[] }) {
  const label = `함께 편집 중: ${names.join(', ')}`
  return (
    <span className="presence" role="status" aria-label={label} title={label}>
      {names.slice(0, 3).map((n) => (
        <span key={n} className="dot">
          {n.slice(0, 1).toUpperCase()}
        </span>
      ))}
      {names.length > 3 && <span className="dot more">+{names.length - 3}</span>}
    </span>
  )
}
