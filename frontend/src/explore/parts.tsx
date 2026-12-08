import type React from 'react'
import { useState, type FormEvent } from 'react'
import { colorOf, type Mode } from '../palette'
import { onNav, startMap, workHref } from './route'
import type { SampleWork, Slot } from './sample'

export const tint = (c: Slot, mode: Mode) => ({ '--c': colorOf(c, mode) }) as React.CSSProperties
export const n = (v: number) => v.toLocaleString('ko-KR')

/** 책 표지처럼 생긴 작품 그림. 늘 밝은 종이색이다. */
export function Cover({ w, rank, mode, big }: { w: SampleWork; rank?: number; mode: Mode; big?: boolean }) {
  return (
    <a href={workHref(w.slug)} onClick={onNav} className={`x-cover${big ? ' big' : ''}`} style={tint(w.color, mode)} aria-label={w.title}>
      {rank !== undefined && <span className="x-rank sm">{rank}</span>}
      <img src={w.img} alt="" />
      <span className="x-ct">{w.title}</span>
    </a>
  )
}

export function MapIcon() {
  return (
    <svg viewBox="0 0 24 24" width="16" aria-hidden="true">
      <circle cx="6" cy="7" r="2.6" fill="none" stroke="currentColor" strokeWidth="2" />
      <circle cx="18" cy="7" r="2.6" fill="none" stroke="currentColor" strokeWidth="2" />
      <circle cx="12" cy="18" r="2.6" fill="none" stroke="currentColor" strokeWidth="2" />
      <path d="M8.5 7h7M7.3 9.3l3.4 6.4M16.7 9.3l-3.4 6.4" stroke="currentColor" strokeWidth="2" />
    </svg>
  )
}

/** 작품 이름을 받아 내 관계도를 새로 만든다 (같은 이름이 있으면 그 작품을 연다). */
export function NewWork({ initial = '', label = '+ 새 관계도', className = 'x-mw add' }: { initial?: string; label?: string; className?: string }) {
  const [open, setOpen] = useState(false)
  const [title, setTitle] = useState(initial)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  if (!open)
    return (
      <button type="button" className={className} onClick={() => setOpen(true)}>
        {label}
      </button>
    )
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!title.trim()) return
    setBusy(true)
    setError(null)
    try {
      await startMap(title)
    } catch {
      setError('서버에 연결하지 못했어요. 잠시 뒤에 다시 해 주세요.')
      setBusy(false)
    }
  }
  return (
    <form className="x-new" onSubmit={submit}>
      <input autoFocus value={title} onChange={(e) => setTitle(e.target.value)} placeholder="작품 이름" aria-label="작품 이름" maxLength={100} />
      <button type="submit" className="x-btn primary" disabled={busy || !title.trim()}>
        {busy ? '만드는 중…' : '만들기'}
      </button>
      <button type="button" className="x-btn" onClick={() => setOpen(false)}>
        취소
      </button>
      {error && <p role="alert">{error}</p>}
    </form>
  )
}
