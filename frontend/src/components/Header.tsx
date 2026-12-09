import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { Mode } from '../palette'
import type { MapDetail, SnapshotInfo, WorkSummary } from '../types'
import { snapLabel } from '../api'
import { genreOptions } from '../genres'
import { Link } from '../router'
import { ChevronIcon, DownloadIcon, MoonIcon, SunIcon } from './icons'

interface Props {
  work: MapDetail | null
  works: WorkSummary[]
  onOpenWork: (w: WorkSummary) => void
  onNewWork: (title: string, genre: string) => void
  onChangeGenre: (genre: string) => void
  snap: SnapshotInfo | null
  saveText: string
  saveError: boolean
  mode: Mode
  onToggleTheme: () => void
  onRenameWork: (t: string) => void
  onSwitch: (id: number) => void
  onNewSnapshot: (name: string, episode: number | null) => void
  onRenameSnapshot: (name: string, episode: number | null) => void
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
          <input
            className="work-title"
            defaultValue={p.work.title}
            key={`${p.work.id}:${p.work.title}`}
            aria-label="작품 이름"
            onBlur={(e) => p.onRenameWork(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
          />
          <WorkPicker {...p} work={p.work} />
        </div>
      )}
      {p.work && p.snap && <SnapshotPicker {...p} work={p.work} snap={p.snap} />}
      <span className={`save${p.saveError ? ' error' : ''}`} role="status">
        {p.saveText}
      </span>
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
        <button type="button" className="primary" onClick={p.onExport} disabled={p.exporting}>
          <DownloadIcon />
          {p.exporting ? '저장 중…' : '이미지로 저장'}
        </button>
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

/** 작품 바꾸기·새 작품 만들기. 시점 메뉴와 같은 모양으로 작품 이름 옆에 붙는다. */
function WorkPicker(p: Props & { work: MapDetail }) {
  const { open, setOpen, box } = useMenu()
  const [title, setTitle] = useState('')
  const [genre, setGenre] = useState('')
  const create = (e: FormEvent) => {
    e.preventDefault()
    if (!title.trim()) return
    p.onNewWork(title.trim(), genre)
    setTitle('')
    setGenre('')
    setOpen(false)
  }
  return (
    <div className="snap" ref={box}>
      <button
        type="button"
        className="work-switch"
        aria-expanded={open}
        aria-haspopup="true"
        aria-label="작품 바꾸기"
        title="작품 바꾸기"
        onClick={() => setOpen(!open)}
      >
        <ChevronIcon />
      </button>
      {open && (
        <div className="snap-menu">
          <span className="mute small">작품 {p.works.length}개</span>
          <ul>
            {p.works.map((w) => (
              <li key={w.id}>
                <button type="button" aria-current={w.id === p.work.workId} onClick={() => (p.onOpenWork(w), setOpen(false))}>
                  {w.title}
                </button>
              </li>
            ))}
          </ul>
          <datalist id="genre-options">
            {genreOptions(p.works).map((g) => (
              <option key={g} value={g} />
            ))}
          </datalist>
          <label className="field">
            <span className="mute small">이 작품 장르 (선택)</span>
            <input
              key={`${p.work.id}:${p.work.genre ?? ''}`}
              list="genre-options"
              placeholder="예: 판타지"
              maxLength={40}
              defaultValue={p.work.genre ?? ''}
              onBlur={(e) => p.onChangeGenre(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
            />
          </label>
          <form onSubmit={create} className="field">
            <label>
              <span className="mute small">새 작품 (빈 관계도로 시작해요)</span>
              <input placeholder="작품 이름" value={title} onChange={(e) => setTitle(e.target.value)} />
            </label>
            <label>
              <span className="mute small">장르 (선택)</span>
              <input list="genre-options" placeholder="예: 판타지" maxLength={40} value={genre} onChange={(e) => setGenre(e.target.value)} />
            </label>
            <button type="submit" className="primary" disabled={!title.trim()}>
              새 작품 만들기
            </button>
          </form>
        </div>
      )}
    </div>
  )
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
        {snapLabel(p.snap)} <ChevronIcon />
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
        </div>
      )}
    </div>
  )
}
