import { useEffect, useRef, useState, type FormEvent } from 'react'
import type { Mode } from '../palette'
import type { WorkDetail } from '../types'
import { ChevronIcon, DownloadIcon, MoonIcon, SunIcon } from './icons'

interface Props {
  work: WorkDetail | null
  snapId: number | null
  snapName: string
  saveText: string
  saveError: boolean
  mode: Mode
  onToggleTheme: () => void
  onRenameWork: (t: string) => void
  onSwitch: (id: number) => void
  onNewSnapshot: (name: string) => void
  onRenameSnapshot: (name: string) => void
  onExport: () => void
  exporting: boolean
}

export function Header(p: Props) {
  return (
    <header>
      <h1>등장인물 관계도</h1>
      {p.work && (
        <input
          className="work-title"
          defaultValue={p.work.title}
          key={p.work.id}
          aria-label="작품 이름"
          onBlur={(e) => p.onRenameWork(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
        />
      )}
      {p.work && p.snapId !== null && <SnapshotPicker {...p} work={p.work} snapId={p.snapId} />}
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

function SnapshotPicker(p: Props & { work: WorkDetail; snapId: number }) {
  const [open, setOpen] = useState(false)
  const [newName, setNewName] = useState('')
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
  const create = (e: FormEvent) => {
    e.preventDefault()
    if (!newName.trim()) return
    p.onNewSnapshot(newName.trim())
    setNewName('')
    setOpen(false)
  }
  return (
    <div className="snap" ref={box}>
      <button type="button" className="pill" aria-expanded={open} aria-haspopup="true" onClick={() => setOpen(!open)}>
        {p.snapName} 기준 <ChevronIcon />
      </button>
      {open && (
        <div className="snap-menu">
          <ul>
            {p.work.snapshots.map((s) => (
              <li key={s.id}>
                <button type="button" aria-current={s.id === p.snapId} onClick={() => (p.onSwitch(s.id), setOpen(false))}>
                  {s.name}
                </button>
              </li>
            ))}
          </ul>
          <label className="field">
            <span className="mute small">지금 시점 이름</span>
            <input
              key={p.snapId}
              defaultValue={p.snapName}
              onBlur={(e) => e.target.value.trim() && e.target.value.trim() !== p.snapName && p.onRenameSnapshot(e.target.value.trim())}
              onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
            />
          </label>
          <form onSubmit={create} className="field">
            <label>
              <span className="mute small">새 시점 (지금 시점의 관계·위치·색을 복사해요)</span>
              <input placeholder="예: 100화 기준" value={newName} onChange={(e) => setNewName(e.target.value)} />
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
