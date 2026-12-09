import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ReactFlowProvider } from '@xyflow/react'
import { api, setReadOnly } from './api'
import { placeMissing } from './layout'
import { parseText, toText } from './parse'
import { autoMain, type Box } from './geometry'
import { personDim, relDim, type Focus } from './look'
import { suggestColor, ENDED, PLAIN } from './palette'
import { useTheme } from './theme'
import { exportPng } from './exportImage'
import type { Affiliation, Card, Direction, MapBrief, MapDetail, Point, Relation, SnapshotDetail, SnapshotInfo } from './types'
import { RelationMap } from './components/RelationMap'
import { Header } from './components/Header'
import { Link, mapPath, navigate } from './router'
import { PersonPanel } from './components/PersonPanel'
import { AffiliationSection } from './components/AffiliationSection'
import { RelationList } from './components/RelationList'
import { BulkDialog } from './components/BulkDialog'
import type { PersonView } from './components/PersonCard'
import { CloseIcon } from './components/icons'
import { useSession } from './account/session'
import { SpoilerGate, seen } from './share/SpoilerGate'
import { ShareDialog } from './share/ShareDialog'
import { ExportDialog } from './share/ExportDialog'
import { ViewPanel } from './share/ViewPanel'

type SaveState = 'saved' | 'saving' | 'error'
const COLOR_ALL_KEY = 'character-map:color-all'

const emptyCard = (name: string): Card => ({
  name,
  x: null,
  y: null,
  description: null,
  badges: null,
  main: null,
  affiliations: [],
  photoVersion: null,
})

const splitBadges = (s: string | null) =>
  (s ?? '')
    .split(',')
    .map((b) => b.trim())
    .filter(Boolean)

/** 사진을 긴 쪽 320px JPEG로 줄인다. 서버에는 이 작은 사진만 저장한다. */
async function shrink(file: File): Promise<Blob> {
  const bmp = await createImageBitmap(file)
  const k = Math.min(1, 320 / Math.max(bmp.width, bmp.height))
  const c = document.createElement('canvas')
  c.width = Math.round(bmp.width * k)
  c.height = Math.round(bmp.height * k)
  c.getContext('2d')!.drawImage(bmp, 0, 0, c.width, c.height)
  return new Promise((ok, fail) => c.toBlob((b) => (b ? ok(b) : fail(new Error('이미지 변환 실패'))), 'image/jpeg', 0.85))
}

/**
 * 관계도 화면 (/maps/{mapId}). work는 이 관계도(작품 정보 포함)다.
 * 멤버는 고치고, 공개 관계도를 보는 비멤버는 읽기만 한다 (정책 5장).
 * 비멤버는 시점마다 스포일러 확인을 누른 뒤에야 관계도 내용과 사진을 불러온다 (정책 8장).
 */
export default function App({ mapId, snapId }: { mapId: number; snapId: number | null }) {
  const [mode, toggleTheme] = useTheme()
  const { user } = useSession()
  const [work, setWork] = useState<MapDetail | null>(null)
  /** 확인 창을 띄울 시점과, 확인하면 할 일 */
  const [gate, setGate] = useState<{ brief: MapBrief; snap: SnapshotInfo; then: () => void } | null>(null)
  const [sharing, setSharing] = useState(false)
  const [exportAsk, setExportAsk] = useState(false)
  const readOnlyRef = useRef(false)
  const [snap, setSnap] = useState<SnapshotInfo | null>(null)
  const [relations, setRelations] = useState<Relation[]>([])
  const [cards, setCards] = useState<Record<string, Card>>({})
  const [labelColors, setLabelColors] = useState<Record<string, string>>({})
  const [positions, setPositions] = useState<Record<string, Point>>({})
  const [selected, setSelected] = useState<string | null>(null)
  const [activeAff, setActiveAff] = useState<number | null>(null)
  const [hover, setHover] = useState<number | null>(null)
  const [colorAll, setColorAll] = useState(() => localStorage.getItem(COLOR_ALL_KEY) === '1')
  const [saveState, setSaveState] = useState<SaveState>('saved')
  const [savedAt, setSavedAt] = useState<Date | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [fitKey, setFitKey] = useState(0)
  const [bulk, setBulk] = useState(false)
  const [exporting, setExporting] = useState(false)
  const boxesRef = useRef<Record<string, Box>>({})

  const track = useCallback(async <T,>(p: Promise<T>): Promise<T | undefined> => {
    // 읽기 전용이면 api가 보내지 않고 거절한다. 저장 상태는 바꾸지 않는다.
    if (readOnlyRef.current) return p.catch(() => undefined)
    setSaveState('saving')
    try {
      const v = await p
      setSaveState('saved')
      setSavedAt(new Date())
      setActionError(null)
      return v
    } catch (e) {
      setSaveState('error')
      setActionError(e instanceof Error ? e.message : String(e))
      return undefined
    }
  }, [])

  const applySnapshot = useCallback(
    async (s: SnapshotDetail) => {
      let rels = s.relations
      const cardMap: Record<string, Card> = {}
      for (const c of s.cards) cardMap[c.name] = c
      // 예전 저장 방식(관계 글)이 남아 있으면 한 줄씩 저장으로 옮긴다 (고칠 수 있는 사람만)
      if (rels.length === 0 && s.relationsText.trim() && !readOnlyRef.current) {
        const parsed = parseText(s.relationsText)
        rels = parsed.relations.map((r, i) => ({ ...r, color: suggestColor(r.label, s.labelColors, i), starred: false }))
        for (const n of parsed.names) cardMap[n] ??= emptyCard(n)
        await api.saveRelations(s.id, rels)
        for (const n of parsed.names.filter((n) => !rels.some((r) => r.a === n || r.b === n))) {
          await api.saveCard(s.id, { name: n, description: null, badges: null, main: null, affiliations: [] })
        }
        await api.saveText(s.id, '')
      }
      const known: Record<string, Point> = {}
      for (const c of Object.values(cardMap)) if (c.x != null && c.y != null) known[c.name] = { x: c.x, y: c.y }
      setSnap({ id: s.id, name: s.name, episode: s.episode })
      setRelations(rels)
      setCards(cardMap)
      setLabelColors(s.labelColors)
      setPositions(known)
      setSelected(null)
      setActiveAff(null)
      setHover(null)
      setFitKey((k) => k + 1)
    },
    [],
  )

  // 주소의 관계도를 연다. 시점은 주소의 ?s=, 없으면 그 관계도의 마지막 시점.
  // 먼저 brief(작품 이름·시점 이름·회차)만 받고, 비멤버면 확인을 누른 뒤에 내용을 받는다.
  useEffect(() => {
    ;(async () => {
      let b: MapBrief
      try {
        b = await api.brief(mapId)
      } catch (e) {
        const status = (e as { status?: number }).status
        setLoadError(status === 404 ? '이 관계도를 찾지 못했어요. 비공개이거나 지워졌을 수 있어요.' : '서버에 연결하지 못했어요.')
        return
      }
      readOnlyRef.current = b.role === 'viewer'
      setReadOnly(readOnlyRef.current)
      const s = b.snapshots.find((x) => x.id === snapId) ?? b.snapshots[b.snapshots.length - 1]
      const open = async () => {
        try {
          const w = await api.map(mapId)
          setWork(w)
          await applySnapshot(await api.snapshot(s.id))
        } catch {
          setLoadError('관계도를 불러오지 못했어요.')
        }
      }
      if (b.role === 'viewer' && !seen(mapId, s.id)) setGate({ brief: b, snap: s, then: open })
      else await open()
    })()
    return () => setReadOnly(false)
    // 시점은 처음 열 때만 주소에서 읽는다 (바꿀 때는 주소만 고친다)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [mapId, applySnapshot])

  // 인물 순서: 카드에 있는 순서, 관계에만 나온 인물은 뒤에
  const names = useMemo(() => {
    const out = Object.keys(cards)
    const seen = new Set(out)
    for (const r of relations)
      for (const n of [r.a, r.b])
        if (!seen.has(n)) {
          seen.add(n)
          out.push(n)
        }
    return out
  }, [cards, relations])

  const degree = useMemo(() => {
    const d = new Map(names.map((n) => [n, 0]))
    for (const r of relations) {
      d.set(r.a, (d.get(r.a) ?? 0) + 1)
      d.set(r.b, (d.get(r.b) ?? 0) + 1)
    }
    return d
  }, [names, relations])
  const isAutoMain = useMemo(() => autoMain(degree), [degree])

  // 새 인물이 생기면 그 인물만 자동 배치하고 위치를 저장한다
  useEffect(() => {
    if (!snap) return
    const added = placeMissing(names, relations, positions)
    if (Object.keys(added).length === 0) return
    setPositions((prev) => ({ ...prev, ...added }))
    if (!readOnlyRef.current) track(api.savePositions(snap.id, added))
  }, [names, relations, positions, snap, track])

  const affiliations = work?.affiliations ?? []
  const members = useMemo(
    () => (activeAff === null ? null : new Set(names.filter((n) => cards[n]?.affiliations.includes(activeAff)))),
    [activeAff, names, cards],
  )
  const related = useMemo(() => {
    if (!selected) return null
    const s = new Set([selected])
    for (const r of relations) {
      if (r.a === selected) s.add(r.b)
      if (r.b === selected) s.add(r.a)
    }
    return s
  }, [relations, selected])
  const focus = useMemo<Focus>(() => ({ hover, selected, members }), [hover, selected, members])

  const photoUrl = useCallback(
    (name: string) => {
      const v = cards[name]?.photoVersion
      return snap && v ? api.photoUrl(snap.id, name, v) : null
    },
    [cards, snap],
  )

  const people = useMemo<PersonView[]>(() => {
    const affById = new Map(affiliations.map((a) => [a.id, a]))
    return names.map((name) => {
      const c = cards[name] ?? emptyCard(name)
      const badges = splitBadges(c.badges)
      return {
        name,
        photoUrl: photoUrl(name),
        affs: c.affiliations.map((id) => affById.get(id)).filter((a): a is Affiliation => !!a),
        badges,
        main: c.main ?? isAutoMain(name),
        dead: badges.includes('사망'),
        dim: personDim(name, relations, focus, related),
        picked: name === selected,
      }
    })
  }, [names, cards, affiliations, photoUrl, isAutoMain, relations, focus, related, selected])

  // ---- 강조 (소속 강조와 인물 선택은 동시에 켜지지 않는다) ----
  const pickPerson = useCallback((name: string | null) => {
    setSelected((cur) => (name === null || cur === name ? null : name))
    if (name !== null) setActiveAff(null)
  }, [])
  const pickAff = useCallback((id: number) => {
    setActiveAff((cur) => (cur === id ? null : id))
    setSelected(null)
  }, [])

  // ---- 관계 ----
  const saveRelations = (next: Relation[]) => {
    setRelations(next)
    setCards((prev) => {
      const out = { ...prev }
      for (const r of next) for (const n of [r.a, r.b]) out[n] ??= emptyCard(n)
      return out
    })
    if (snap) track(api.saveRelations(snap.id, next))
  }
  const addRelation = (r: { a: string; b: string; kind: Direction; label: string }) => {
    const color = suggestColor(r.label, labelColors, relations.length)
    saveRelations([...relations, { ...r, color, starred: false, status: 'open' }])
  }
  const changeRelation = (i: number, patch: Partial<Relation>) => {
    const next = relations.map((r, k) => (k === i ? { ...r, ...patch } : r))
    if (patch.color) setLabelColors((m) => ({ ...m, [next[i].label]: patch.color! }))
    saveRelations(next)
  }
  const deleteRelation = (i: number) => {
    setHover(null)
    saveRelations(relations.filter((_, k) => k !== i))
  }
  const applyBulk = (text: string) => {
    const parsed = parseText(text)
    const old = new Map(relations.map((r) => [`${r.a}\u0000${r.b}\u0000${r.label}`, r]))
    const next = parsed.relations.map((r, i) => {
      const o = old.get(`${r.a}\u0000${r.b}\u0000${r.label}`)
      return { ...r, color: o?.color ?? suggestColor(r.label, labelColors, i), starred: o?.starred ?? false }
    })
    saveRelations(next)
    for (const n of parsed.names) if (!cards[n]) addPerson(n)
  }

  // ---- 인물 ----
  const addPerson = (name: string) => {
    if (!snap || cards[name]) return
    setCards((prev) => ({ ...prev, [name]: emptyCard(name) }))
    track(api.saveCard(snap.id, { name, description: null, badges: null, main: null, affiliations: [] }))
  }
  const saveCard = (name: string, patch: Partial<Card>) => {
    if (!snap) return
    const c = { ...(cards[name] ?? emptyCard(name)), ...patch }
    setCards((prev) => ({ ...prev, [name]: c }))
    track(api.saveCard(snap.id, { name, description: c.description, badges: c.badges, main: c.main, affiliations: c.affiliations }))
  }
  const deletePerson = (name: string) => {
    if (!snap) return
    const n = relations.filter((r) => r.a === name || r.b === name).length
    if (!window.confirm(`${name}을(를) 이 시점에서 지울까요?${n ? ` 이 인물의 관계 ${n}개도 같이 지워져요.` : ''}`)) return
    setRelations((rs) => rs.filter((r) => r.a !== name && r.b !== name))
    setCards(({ [name]: _, ...rest }) => rest)
    setPositions(({ [name]: _, ...rest }) => rest)
    setSelected(null)
    track(api.deleteCard(snap.id, name))
  }
  const uploadPhoto = async (name: string, file: File) => {
    if (!snap) return
    const blob = await shrink(file)
    const res = await track(api.savePhoto(snap.id, name, blob))
    if (res) setCards((prev) => ({ ...prev, [name]: { ...(prev[name] ?? emptyCard(name)), photoVersion: res.photoVersion } }))
  }
  const removePhoto = (name: string) => {
    if (!snap) return
    setCards((prev) => ({ ...prev, [name]: { ...prev[name], photoVersion: null } }))
    track(api.deletePhoto(snap.id, name))
  }
  const onMove = (name: string, p: Point) => {
    if (!snap) return
    setPositions((prev) => ({ ...prev, [name]: p }))
    if (!readOnlyRef.current) track(api.savePositions(snap.id, { [name]: p }))
  }
  const relayout = async () => {
    if (!snap) return
    await track(api.clearPositions(snap.id))
    setPositions({})
    setFitKey((k) => k + 1)
  }

  // ---- 소속 ----
  const addAffiliation = async (name: string): Promise<Affiliation> => {
    const a = await api.addAffiliation(work!.id, name)
    setWork((w) => (w && !w.affiliations.some((x) => x.id === a.id) ? { ...w, affiliations: [...w.affiliations, a] } : w))
    return a
  }
  const renameAffiliation = async (id: number, name: string) => {
    const a = await track(api.renameAffiliation(id, name))
    if (a) setWork((w) => w && { ...w, affiliations: w.affiliations.map((x) => (x.id === id ? a : x)) })
  }
  const deleteAffiliation = (a: Affiliation) => {
    if (!window.confirm(`"${a.name}" 소속을 지울까요? 이 작품의 모든 시점에서 붙어 있던 인물에게서도 빠져요.`)) return
    setWork((w) => w && { ...w, affiliations: w.affiliations.filter((x) => x.id !== a.id) })
    setCards((prev) =>
      Object.fromEntries(Object.entries(prev).map(([n, c]) => [n, { ...c, affiliations: c.affiliations.filter((x) => x !== a.id) }])),
    )
    if (activeAff === a.id) setActiveAff(null)
    track(api.deleteAffiliation(a.id))
  }
  const affCounts = useMemo(() => {
    const m = new Map<number, number>()
    for (const n of names) for (const id of cards[n]?.affiliations ?? []) m.set(id, (m.get(id) ?? 0) + 1)
    return m
  }, [names, cards])

  // ---- 시점 ----
  const switchSnapshot = async (id: number) => {
    if (snap?.id === id || !work) return
    const go = async () => {
      let s: SnapshotDetail
      try {
        s = await api.snapshot(id)
      } catch (e) {
        setActionError(e instanceof Error ? e.message : String(e))
        return
      }
      navigate(mapPath(work.id, id), { replace: true })
      await applySnapshot(s)
    }
    // 비멤버는 다른 시점으로 바꿀 때 그 시점의 회차로 다시 묻는다
    const target = work.snapshots.find((x) => x.id === id)
    if (work.role === 'viewer' && target && !seen(work.id, id)) {
      setGate({ brief: { id: work.id, workId: work.workId, title: work.title, role: work.role, snapshots: work.snapshots }, snap: target, then: go })
    } else await go()
  }
  const newSnapshot = async (name: string, episode: number | null) => {
    if (!work || !snap) return
    const s = await track(api.createSnapshot(work.id, name, snap.id, episode))
    if (!s) return
    setWork({ ...work, snapshots: [...work.snapshots, s] })
    await switchSnapshot(s.id)
  }
  const renameSnapshot = async (name: string, episode: number | null) => {
    if (!work || !snap) return
    setSnap({ ...snap, name, episode })
    setWork({ ...work, snapshots: work.snapshots.map((s) => (s.id === snap.id ? { ...s, name, episode } : s)) })
    track(api.updateSnapshot(snap.id, name, episode))
  }

  const doExport = async (photos: boolean) => {
    setExportAsk(false)
    if (!work || !snap) return
    setExporting(true)
    try {
      await exportPng({ people, boxes: boxesRef.current, relations, colorAll, workTitle: work.title, snap, photos })
    } catch (e) {
      setActionError(`이미지를 만들지 못했어요: ${e instanceof Error ? e.message : e}`)
    } finally {
      setExporting(false)
    }
  }

  const canEdit = !!work && work.role !== 'viewer'
  const time = savedAt?.toLocaleTimeString('ko-KR', { hour: 'numeric', minute: '2-digit' })
  const saveText = saveState === 'saving' ? '저장 중…' : saveState === 'error' ? '저장 실패' : time ? `마지막 저장 ${time}` : '저장됨'
  const selCard = selected ? (cards[selected] ?? emptyCard(selected)) : null
  const activeAffName = affiliations.find((a) => a.id === activeAff)?.name
  const loners = names.filter((n) => !relations.some((r) => r.a === n || r.b === n))

  return (
    <div className="app">
      <Header
        work={work}
        snap={snap}
        saveText={saveText}
        saveError={saveState === 'error'}
        mode={mode}
        onToggleTheme={toggleTheme}
        canEdit={canEdit}
        onSwitch={switchSnapshot}
        onNewSnapshot={newSnapshot}
        onRenameSnapshot={renameSnapshot}
        onShare={() => setSharing(true)}
        onExport={() => setExportAsk(true)}
        exporting={exporting}
      />
      {gate && (
        <SpoilerGate
          mapId={gate.brief.id}
          title={gate.brief.title}
          snap={gate.snap}
          onOk={() => {
            const then = gate.then
            setGate(null)
            then()
          }}
        />
      )}
      {sharing && work && user && <ShareDialog map={work} me={user} onChanged={setWork} onClose={() => setSharing(false)} />}
      {exportAsk && <ExportDialog member={canEdit} onExport={doExport} onClose={() => setExportAsk(false)} />}
      <main className="grid-bg">
        {loadError ? (
          <div className="empty">
            <p>
              {loadError}
              <br />
              <Link to="/">홈으로 가기</Link>
            </p>
          </div>
        ) : !snap ? (
          <div className="empty" role="status">
            {gate ? '확인을 누르면 관계도를 불러와요.' : '불러오는 중…'}
          </div>
        ) : names.length === 0 ? (
          <div className="empty">
            {canEdit ? '오른쪽 관계 목록에서 관계를 추가하면 여기에 관계도가 그려져요.' : '이 시점에는 아직 관계가 없어요.'}
          </div>
        ) : (
          <ReactFlowProvider>
            <RelationMap
              people={people}
              positions={positions}
              relations={relations}
              mode={mode}
              colorAll={colorAll}
              focus={focus}
              activeAff={activeAff}
              onHover={setHover}
              onSelect={pickPerson}
              onAff={pickAff}
              onMove={onMove}
              draggable={canEdit}
              fitKey={fitKey}
              boxesRef={boxesRef}
            />
          </ReactFlowProvider>
        )}
        {members && (
          <div className="aff-banner" role="status">
            <span>
              <b>{activeAffName}</b> 소속 {members.size}명만 보는 중
            </span>
            <button type="button" aria-label="소속 강조 끄기" onClick={() => setActiveAff(null)}>
              <CloseIcon />
            </button>
          </div>
        )}
        {work?.hidden && (
          <div className="hidden-band" role="status">
            신고로 공개가 멈췄어요 · 사유: {work.hidden} · 다시 올려 달라고 운영자에게 요청할 수 있어요
          </div>
        )}
        {canEdit && (
          <button type="button" className="relayout" onClick={relayout}>
            다시 배치
          </button>
        )}
        <div className="legend" aria-label="선 모양 안내">
          <span>
            <svg width="28" height="6" aria-hidden="true">
              <line x1="1" y1="3" x2="27" y2="3" stroke="var(--ink)" strokeWidth="2.4" strokeLinecap="round" />
            </svg>
            모두 아는 관계
          </span>
          <span>
            <svg width="28" height="6" aria-hidden="true">
              <line x1="1" y1="3" x2="27" y2="3" stroke="var(--ink)" strokeWidth="2.4" strokeDasharray="7 6" />
            </svg>
            숨긴 관계 (비밀)
          </span>
          <span>
            <svg width="28" height="6" aria-hidden="true">
              <line x1="1" y1="3" x2="27" y2="3" stroke={ENDED[mode]} strokeWidth="2.4" strokeLinecap="round" />
            </svg>
            끝난 관계
          </span>
          {!colorAll && (
            <span>
              <svg width="28" height="6" aria-hidden="true">
                <line x1="1" y1="3" x2="27" y2="3" stroke={PLAIN[mode]} strokeWidth="2.4" strokeLinecap="round" />
              </svg>
              주요 관계가 아닌 선 (별표로 바꿔요)
            </span>
          )}
          <label className="check">
            <input
              type="checkbox"
              checked={colorAll}
              onChange={(e) => {
                setColorAll(e.target.checked)
                localStorage.setItem(COLOR_ALL_KEY, e.target.checked ? '1' : '0')
              }}
            />
            모든 관계 색으로 보기
          </label>
        </div>
      </main>

      <aside className="sidebar">
        {actionError && (
          <p className="warn" role="alert">
            {actionError}
          </p>
        )}
        {work && !canEdit && <ViewPanel owner={work.owner} relations={relations} selected={selCard} signedIn={!!user} />}
        {canEdit && selCard && snap && (
          <PersonPanel
            key={selCard.name}
            card={selCard}
            photoUrl={photoUrl(selCard.name)}
            degree={degree.get(selCard.name) ?? 0}
            isMain={selCard.main ?? isAutoMain(selCard.name)}
            autoMain={isAutoMain(selCard.name)}
            affiliations={affiliations}
            activeAff={activeAff}
            onAff={pickAff}
            onSave={(patch) => saveCard(selCard.name, patch)}
            onAddAffiliation={addAffiliation}
            onPhoto={(f) => uploadPhoto(selCard.name, f)}
            onRemovePhoto={() => removePhoto(selCard.name)}
            onDelete={() => deletePerson(selCard.name)}
          />
        )}
        {work && canEdit && (
          <AffiliationSection
            affiliations={affiliations}
            counts={affCounts}
            active={activeAff}
            onPick={pickAff}
            onAdd={(n) => track(addAffiliation(n))}
            onRename={renameAffiliation}
            onDelete={deleteAffiliation}
          />
        )}
        {canEdit && (
          <RelationList
            relations={relations}
            names={names}
            snapName={snap?.name ?? ''}
            mode={mode}
            colorAll={colorAll}
            dimRow={(i) =>
              // 선 강조 중이면 나머지 줄은 조금만(0.45), 소속 강조·인물 선택이면 더(0.35) 흐리게 (시안 Main rows.op)
              hover !== null
                ? relDim(relations[i], i, focus, null) ? 'soft' : ''
                : relDim(relations[i], i, { ...focus, hover: null }, null) ? 'dim' : ''
            }
            hover={hover}
            onHover={setHover}
            onAdd={addRelation}
            onAddPerson={addPerson}
            onChange={changeRelation}
            onDelete={deleteRelation}
            onBulk={() => setBulk(true)}
          />
        )}
      </aside>
      {bulk && <BulkDialog initial={toText(relations, loners)} onApply={applyBulk} onClose={() => setBulk(false)} />}
    </div>
  )
}
