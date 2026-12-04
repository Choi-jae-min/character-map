import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ReactFlowProvider } from '@xyflow/react'
import { api } from './api'
import { placeMissing } from './layout'
import { parse } from './parse'
import type { Point, SnapshotDetail, WorkDetail } from './types'
import { RelationMap } from './components/RelationMap'
import { Sidebar } from './components/Sidebar'

type SaveState = 'saved' | 'saving' | 'error'

export default function App() {
  const [work, setWork] = useState<WorkDetail | null>(null)
  const [snap, setSnap] = useState<SnapshotDetail | null>(null)
  const [text, setText] = useState('')
  const [positions, setPositions] = useState<Record<string, Point>>({})
  const [selected, setSelected] = useState<string | null>(null)
  const [saveState, setSaveState] = useState<SaveState>('saved')
  const [loadError, setLoadError] = useState<string | null>(null)
  const [fitKey, setFitKey] = useState(0)
  const textTimer = useRef<ReturnType<typeof setTimeout>>(undefined)

  // 처음 열 때: 첫 작품의 첫 시점을 불러온다
  useEffect(() => {
    ;(async () => {
      try {
        const works = await api.works()
        if (works.length === 0) return
        const w = await api.work(works[0].id)
        const s = await api.snapshot(w.snapshots[0].id)
        setWork(w)
        setSnap(s)
        setText(s.relationsText)
        const known: Record<string, Point> = {}
        for (const c of s.cards) if (c.x != null && c.y != null) known[c.name] = { x: c.x, y: c.y }
        setPositions(known)
        setFitKey((k) => k + 1)
      } catch (e) {
        setLoadError('서버에 연결하지 못했어요. backend가 켜져 있는지 확인해 주세요.')
      }
    })()
  }, [])

  const parsed = useMemo(() => parse(text), [text])

  const track = useCallback(async (p: Promise<unknown>) => {
    setSaveState('saving')
    try {
      await p
      setSaveState('saved')
    } catch {
      setSaveState('error')
    }
  }, [])

  // 새 인물이 생기면 그 인물만 자동 배치하고 위치를 저장한다
  useEffect(() => {
    if (!snap) return
    const added = placeMissing(parsed.names, parsed.relations, positions)
    if (Object.keys(added).length === 0) return
    setPositions((prev) => ({ ...prev, ...added }))
    track(api.savePositions(snap.id, added))
  }, [parsed, positions, snap, track])

  const onText = (t: string) => {
    setText(t)
    if (!snap) return
    setSaveState('saving')
    clearTimeout(textTimer.current)
    textTimer.current = setTimeout(() => track(api.saveText(snap.id, t)), 600)
  }

  const onMove = (name: string, p: Point) => {
    if (!snap) return
    setPositions((prev) => ({ ...prev, [name]: p }))
    track(api.savePositions(snap.id, { [name]: p }))
  }

  const relayout = async () => {
    if (!snap) return
    await track(api.clearPositions(snap.id))
    setPositions({})
    setFitKey((k) => k + 1)
  }

  const rename = (title: string) => {
    if (!work || !title.trim() || title === work.title) return
    setWork({ ...work, title })
    track(api.renameWork(work.id, title.trim()))
  }

  return (
    <div className="app">
      <header>
        <h1>등장인물 관계도</h1>
        {work && (
          <input
            className="work-title"
            defaultValue={work.title}
            key={work.id}
            aria-label="작품 이름"
            onBlur={(e) => rename(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
          />
        )}
        {snap && <span className="chip">{snap.name} 기준</span>}
        <span className={`save ${saveState}`}>
          {saveState === 'saved' ? '저장됨' : saveState === 'saving' ? '저장 중…' : '저장 실패'}
        </span>
      </header>
      <main>
        {loadError ? (
          <div className="empty">{loadError}</div>
        ) : parsed.names.length === 0 ? (
          <div className="empty">왼쪽에 관계를 한 줄씩 적으면 여기에 관계도가 그려져요.</div>
        ) : (
          <ReactFlowProvider>
            <RelationMap
              parsed={parsed}
              positions={positions}
              selected={selected}
              onSelect={setSelected}
              onMove={onMove}
              fitKey={fitKey}
            />
          </ReactFlowProvider>
        )}
        <div className="tools">
          <button type="button" onClick={relayout}>
            다시 배치
          </button>
        </div>
      </main>
      <Sidebar text={text} onText={onText} parsed={parsed} selected={selected} />
    </div>
  )
}
