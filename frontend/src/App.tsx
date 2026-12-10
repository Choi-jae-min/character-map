import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ReactFlowProvider } from '@xyflow/react'
import { api, ApiError, setReadOnly } from './api'
import { placeMissing } from './layout'
import { parseText, toText } from './parse'
import { autoMain, type Box } from './geometry'
import { personDim, relDim, type Focus } from './look'
import { suggestColor, ENDED, PLAIN } from './palette'
import { useTheme } from './theme'
import { exportPng } from './exportImage'
import type { Affiliation, Card, Direction, MapBrief, MapDetail, Point, Relation, RelationRow, SnapshotDetail, SnapshotInfo } from './types'
import { canEditRole } from './types'
import { RelationMap } from './components/RelationMap'
import { Header } from './components/Header'
import { Link, mapPath, navigate } from './router'
import { PersonPanel } from './components/PersonPanel'
import { AffiliationSection } from './components/AffiliationSection'
import { RelationList } from './components/RelationList'
import { BulkDialog } from './components/BulkDialog'
import type { PersonView } from './components/PersonCard'
import { CloseIcon } from './components/icons'
import { refresh, useSession } from './account/session'
import { SpoilerGate, seen } from './share/SpoilerGate'
import { ShareDialog } from './share/ShareDialog'
import { ExportDialog } from './share/ExportDialog'
import { ViewPanel } from './share/ViewPanel'
import { AdminPanel } from './share/AdminPanel'
import type { DragEvent, Op, OpEvent } from './live/ops'
import { ENDED as LIVE_ENDED, useLive } from './live/useLive'
import { ConflictDialog, type Conflict } from './live/ConflictDialog'

const COLOR_ALL_KEY = 'character-map:color-all'

const emptyCard = (name: string): Card => ({
  id: 0,
  rev: 0,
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

/** id가 같은 것을 바꾸거나 뒤에 더한다. 이미 더 새 rev를 갖고 있으면 그대로 둔다 (알림이 늦게 와도). */
function upsert<T extends { id: number; rev?: number }>(list: T[], x: T): T[] {
  const i = list.findIndex((y) => y.id === x.id)
  if (i < 0) return [...list, x]
  if ((list[i].rev ?? 0) > (x.rev ?? 0)) return list
  return list.map((y, k) => (k === i ? x : y))
}

function putCard(cards: Record<string, Card>, c: Card): Record<string, Card> {
  const old = cards[c.name]
  if (old && old.id === c.id && old.rev > c.rev) return cards
  return { ...cards, [c.name]: c }
}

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

const errText = (e: unknown) => (e instanceof Error ? e.message : String(e))

/**
 * 관계도 화면 (/maps/{mapId}). work는 이 관계도(작품 정보 포함)다.
 * 멤버는 고치고, 공개 관계도를 보는 비멤버는 읽기만 한다 (정책 5장).
 * 비멤버는 시점마다 스포일러 확인을 누른 뒤에야 관계도 내용과 사진을 불러온다 (정책 8장).
 *
 * 고치기는 한 줄씩 서버로 보낸다 (POST /ops). 화면을 먼저 바꾸고, 서버가 돌려준 값(새 rev)으로 맞춘다.
 * 같은 줄을 연달아 고치면 앞의 저장이 끝난 뒤 새 rev로 보낸다. 다른 멤버의 고치기는 실시간 연결로 받는다.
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
  const [relations, setRelations] = useState<RelationRow[]>([])
  const [cards, setCards] = useState<Record<string, Card>>({})
  const [labelColors, setLabelColors] = useState<Record<string, string>>({})
  const [positions, setPositions] = useState<Record<string, Point>>({})
  const [selected, setSelected] = useState<string | null>(null)
  const [activeAff, setActiveAff] = useState<number | null>(null)
  const [hover, setHover] = useState<number | null>(null)
  const [colorAll, setColorAll] = useState(() => localStorage.getItem(COLOR_ALL_KEY) === '1')
  const [pending, setPending] = useState(0)
  const [failed, setFailed] = useState(false)
  const [savedAt, setSavedAt] = useState<Date | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [conflict, setConflict] = useState<(Conflict & { op: Op }) | null>(null)
  const [fitKey, setFitKey] = useState(0)
  const [bulk, setBulk] = useState(false)
  const [exporting, setExporting] = useState(false)
  const boxesRef = useRef<Record<string, Box>>({})

  // 연산을 만들 때·알림을 받을 때 지금 값을 읽는 곳 (state는 다음 그리기 때 바뀌므로)
  const snapRef = useRef(snap)
  snapRef.current = snap
  const relRef = useRef(relations)
  relRef.current = relations
  const cardRef = useRef(cards)
  cardRef.current = cards
  const workRef = useRef(work)
  workRef.current = work
  /** 내가 인물을 더했을 때만 새 자리(자동 배치)를 저장한다. 다른 멤버가 더한 인물은 그 사람이 저장한다. */
  const placeRef = useRef(false)
  /** 같은 줄 연산은 차례로 (앞의 응답으로 받은 rev를 다음에 쓴다) */
  const chains = useRef(new Map<string, Promise<unknown>>())

  /** 저장이 끝난 연산을 화면에 반영한다 (내 응답이든 다른 멤버 알림이든 같은 모양). */
  const applyEvent = useCallback((e: OpEvent) => {
    const d = e.data
    const here = e.snapshotId != null && e.snapshotId === snapRef.current?.id
    switch (e.type) {
      case 'relation.add':
      case 'relation.update':
        if (!here) break
        setRelations((rs) => upsert(rs, d.relation))
        setCards((cs) => (d.cards as Card[]).reduce(putCard, cs))
        if (d.relation.color) setLabelColors((m) => ({ ...m, [d.relation.label]: d.relation.color }))
        break
      case 'relation.delete':
        if (here) setRelations((rs) => rs.filter((r) => r.id !== d.id))
        break
      case 'card.add':
      case 'card.update':
        if (here) setCards((cs) => putCard(cs, d))
        break
      case 'card.delete':
        if (!here) break
        setCards(({ [d.name]: _, ...rest }) => rest)
        setRelations((rs) => rs.filter((r) => !d.relations.includes(r.id)))
        setPositions(({ [d.name]: _, ...rest }) => rest)
        setSelected((s) => (s === d.name ? null : s))
        break
      case 'position.set': {
        const c = here ? Object.values(cardRef.current).find((x) => x.id === d.id) : null
        if (c) setPositions((p) => ({ ...p, [c.name]: { x: d.x, y: d.y } }))
        break
      }
      case 'position.clear':
        if (here) setPositions({})
        break
      case 'photo.set':
      case 'photo.delete':
        if (here) setCards((cs) => (cs[d.name] ? { ...cs, [d.name]: { ...cs[d.name], photoVersion: d.photoVersion ?? null } } : cs))
        break
      case 'affiliation.add':
      case 'affiliation.update':
        setWork((w) => w && { ...w, affiliations: upsert(w.affiliations, d) })
        break
      case 'affiliation.delete':
        setWork((w) => w && { ...w, affiliations: w.affiliations.filter((a) => a.id !== d.id) })
        setCards((cs) => Object.fromEntries(Object.entries(cs).map(([n, c]) => [n, { ...c, affiliations: c.affiliations.filter((x) => x !== d.id) }])))
        setActiveAff((a) => (a === d.id ? null : a))
        break
      case 'snapshot.add':
      case 'snapshot.update':
        setWork((w) => w && { ...w, snapshots: upsert(w.snapshots, d) })
        if (snapRef.current?.id === d.id) setSnap((s) => s && { ...s, ...d })
        break
    }
  }, [])

  const applySnapshot = useCallback(async (s: SnapshotDetail, keepView = false) => {
    // 예전 저장 방식(관계 글)이 남아 있으면 한 줄씩 저장으로 옮긴다 (고칠 수 있는 사람만)
    if (s.relations.length === 0 && s.relationsText.trim() && !readOnlyRef.current) {
      const parsed = parseText(s.relationsText)
      for (const [i, r] of parsed.relations.entries()) {
        await api.op(mapId, { type: 'relation.add', snapshotId: s.id, ...r, color: suggestColor(r.label, s.labelColors, i), starred: false })
      }
      for (const n of parsed.names) await api.op(mapId, { type: 'card.add', snapshotId: s.id, name: n })
      await api.op(mapId, { type: 'snapshot.update', id: s.id, rev: s.rev, clearText: true })
      s = await api.snapshot(s.id)
    }
    const cardMap: Record<string, Card> = {}
    for (const c of s.cards) cardMap[c.name] = c
    const known: Record<string, Point> = {}
    for (const c of s.cards) if (c.x != null && c.y != null) known[c.name] = { x: c.x, y: c.y }
    setSnap({ id: s.id, rev: s.rev, name: s.name, episode: s.episode })
    setRelations(s.relations)
    setCards(cardMap)
    setLabelColors(s.labelColors)
    setPositions(known)
    if (keepView) return
    setSelected(null)
    setActiveAff(null)
    setHover(null)
    setFitKey((k) => k + 1)
  }, [mapId])

  /** 서버 값으로 다시 맞춘다 (저장 실패, 놓친 연산이 너무 많을 때). */
  const resync = useCallback(async () => {
    try {
      setWork(await api.map(mapId))
      if (snapRef.current) await applySnapshot(await api.snapshot(snapRef.current.id), true)
    } catch (e) {
      setActionError(errText(e))
    }
  }, [mapId, applySnapshot])

  const [draggedBy, setDraggedBy] = useState<Record<string, string>>({})
  const dragTimers = useRef<Record<string, ReturnType<typeof setTimeout>>>({})
  const onDrag = useCallback((d: DragEvent) => {
    if (d.snapshotId !== snapRef.current?.id) return
    const c = Object.values(cardRef.current).find((x) => x.id === d.id)
    if (!c) return
    setPositions((p) => ({ ...p, [c.name]: { x: d.x, y: d.y } }))
    // 누가 끄는 중인지 잠깐 보여 준다 (1.5초 동안 소식이 없으면 지운다)
    setDraggedBy((m) => ({ ...m, [c.name]: d.by }))
    clearTimeout(dragTimers.current[c.name])
    dragTimers.current[c.name] = setTimeout(() => setDraggedBy(({ [c.name]: _, ...rest }) => rest), 1500)
  }, [])

  const onEnded = useCallback((code: number) => {
    // 더 고칠 수 없다: 내용을 비우고 읽기 전용으로 (다시 보려면 새로 열어야 권한을 다시 확인한다)
    setLoadError(LIVE_ENDED[code])
    setSnap(null)
    setRelations([])
    setCards({})
    setWork(null)
    readOnlyRef.current = true
    setReadOnly(true)
    if (code === 4401) refresh()
  }, [])

  const canEdit = !!work && canEditRole(work.role)
  const live = useLive(mapId, canEdit && !loadError, work?.version ?? 0, { onOp: applyEvent, onDrag, onReload: resync, onEnded })

  /** 연산 하나 보내기. 충돌이면 화면을 서버 값으로 바꾸고 고르게 한다. 다른 실패면 서버 값으로 다시 맞춘다. */
  const send = useCallback(
    async (op: Op): Promise<OpEvent | undefined> => {
      if (readOnlyRef.current) return undefined
      setPending((n) => n + 1)
      try {
        const e = await api.op(mapId, op)
        if (live.accept(e)) applyEvent(e)
        setFailed(false)
        setActionError(null)
        setSavedAt(new Date())
        return e
      } catch (err) {
        if (err instanceof ApiError && err.status === 409 && err.code === 'CONFLICT') {
          const c = err.body as unknown as Conflict
          const kind = op.type.split('.')[0]
          if (kind === 'relation') setRelations((rs) => upsert(rs, c.theirs))
          else if (kind === 'card') setCards((cs) => putCard(cs, c.theirs))
          else if (kind === 'affiliation') setWork((w) => w && { ...w, affiliations: upsert(w.affiliations, c.theirs) })
          else if (kind === 'snapshot') applyEvent({ t: 'op', seq: 0, type: 'snapshot.update', by: c.by, clientOpId: null, snapshotId: c.theirs.id, data: c.theirs })
          setConflict({ ...c, mine: op, op })
        } else {
          setFailed(true)
          setActionError(errText(err))
          resync()
        }
        return undefined
      } finally {
        setPending((n) => n - 1)
      }
    },
    [mapId, live, applyEvent, resync],
  )

  /** 같은 줄(key) 연산은 앞의 것이 끝난 뒤 만든다. make가 null이면 보내지 않는다 (그사이 지워짐). */
  const queue = useCallback(
    (key: string, make: () => Op | null) => {
      const prev = chains.current.get(key) ?? Promise.resolve()
      const next = prev.then(() => {
        const op = make()
        return op ? send(op) : undefined
      })
      chains.current.set(key, next)
      next.finally(() => chains.current.get(key) === next && chains.current.delete(key))
      return next
    },
    [send],
  )

  /** 사진처럼 연산 밖에서 저장할 때도 "저장 중"을 보인다 */
  const busy = useCallback(async <T,>(p: Promise<T>): Promise<T | undefined> => {
    setPending((n) => n + 1)
    try {
      const v = await p
      setFailed(false)
      setSavedAt(new Date())
      return v
    } catch (e) {
      setFailed(true)
      setActionError(errText(e))
      return undefined
    } finally {
      setPending((n) => n - 1)
    }
  }, [])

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
      readOnlyRef.current = !canEditRole(b.role)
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

  // 새 인물이 생기면 그 인물만 자동 배치한다. 내가 더한 인물이면 그 자리를 저장한다.
  useEffect(() => {
    if (!snap) return
    const added = placeMissing(names, relations, positions)
    if (Object.keys(added).length === 0) return
    setPositions((prev) => ({ ...prev, ...added }))
    if (!placeRef.current || readOnlyRef.current) return
    placeRef.current = false
    for (const [name, p] of Object.entries(added)) {
      const id = cards[name]?.id
      if (id) send({ type: 'position.set', id, x: p.x, y: p.y })
    }
  }, [names, relations, positions, snap, cards, send])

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
        by: draggedBy[name],
      }
    })
  }, [names, cards, affiliations, photoUrl, isAutoMain, relations, focus, related, selected, draggedBy])

  // ---- 강조 (소속 강조와 인물 선택은 동시에 켜지지 않는다) ----
  const pickPerson = useCallback((name: string | null) => {
    setSelected((cur) => (name === null || cur === name ? null : name))
    if (name !== null) setActiveAff(null)
  }, [])
  const pickAff = useCallback((id: number) => {
    setActiveAff((cur) => (cur === id ? null : id))
    setSelected(null)
  }, [])

  // ---- 관계 (한 줄씩) ----
  const relRev = (id: number) => relRef.current.find((r) => r.id === id)?.rev
  const addRelation = (r: { a: string; b: string; kind: Direction; label: string }) => {
    if (!snap) return
    const color = suggestColor(r.label, labelColors, relations.length)
    placeRef.current = true
    send({ type: 'relation.add', snapshotId: snap.id, ...r, color, starred: false, status: 'open' })
  }
  const changeRelation = (i: number, patch: Partial<Relation>) => {
    const id = relations[i]?.id
    if (!id) return
    setRelations((rs) => rs.map((r) => (r.id === id ? { ...r, ...patch } : r)))
    if (patch.color) setLabelColors((m) => ({ ...m, [relations[i].label]: patch.color! }))
    if (patch.a || patch.b) placeRef.current = true
    const { color, ...rest } = patch
    queue(`relation:${id}`, () => {
      const rev = relRev(id)
      return rev == null ? null : { type: 'relation.update', id, rev, ...rest, ...(color !== undefined ? { color: color ?? '' } : {}) }
    })
  }
  const deleteRelation = (i: number) => {
    const id = relations[i]?.id
    if (!id) return
    const rev = relations[i].rev
    setHover(null)
    setRelations((rs) => rs.filter((r) => r.id !== id))
    // 지우기 전에 고치기가 진행 중이면 그 응답의 rev로
    queue(`relation:${id}`, () => ({ type: 'relation.delete', id, rev: relRev(id) ?? rev }))
  }
  /** 글로 한꺼번에: 같은 줄(인물·관계 이름)은 두고, 없어진 줄은 지우고, 새 줄은 더한다. */
  const applyBulk = async (text: string) => {
    if (!snap) return
    const parsed = parseText(text)
    const key = (r: { a: string; b: string; label: string }) => `${r.a}\u0000${r.b}\u0000${r.label}`
    const old = new Map(relations.map((r) => [key(r), r]))
    const wanted = new Set(parsed.relations.map(key))
    for (const r of relations) if (!wanted.has(key(r))) await send({ type: 'relation.delete', id: r.id, rev: r.rev })
    placeRef.current = true
    for (const [i, r] of parsed.relations.entries()) {
      const o = old.get(key(r))
      if (!o) await send({ type: 'relation.add', snapshotId: snap.id, ...r, color: suggestColor(r.label, labelColors, i), starred: false })
      else if (o.kind !== r.kind || o.status !== r.status) await send({ type: 'relation.update', id: o.id, rev: o.rev, kind: r.kind, status: r.status })
    }
    for (const n of parsed.names) if (!cardRef.current[n]) await send({ type: 'card.add', snapshotId: snap.id, name: n })
  }

  // ---- 인물 ----
  const cardRev = (name: string, id: number) => (cardRef.current[name]?.id === id ? cardRef.current[name].rev : undefined)
  const addPerson = (name: string) => {
    if (!snap || cards[name]) return
    placeRef.current = true
    send({ type: 'card.add', snapshotId: snap.id, name })
  }
  const saveCard = (name: string, patch: Partial<Card>) => {
    const c = cards[name]
    if (!c?.id) return
    setCards((prev) => ({ ...prev, [name]: { ...c, ...patch } }))
    const fields = {
      ...(patch.description !== undefined ? { description: patch.description ?? '' } : {}),
      ...(patch.badges !== undefined ? { badges: patch.badges ?? '' } : {}),
      ...(patch.affiliations !== undefined ? { affiliations: patch.affiliations } : {}),
      ...('main' in patch ? (patch.main == null ? { clearMain: true } : { main: patch.main }) : {}),
    }
    queue(`card:${c.id}`, () => {
      const rev = cardRev(name, c.id)
      return rev == null ? null : { type: 'card.update', id: c.id, rev, ...fields }
    })
  }
  const deletePerson = (name: string) => {
    const c = cards[name]
    if (!c?.id) return
    const n = relations.filter((r) => r.a === name || r.b === name).length
    if (!window.confirm(`${name}을(를) 이 시점에서 지울까요?${n ? ` 이 인물의 관계 ${n}개도 같이 지워져요.` : ''}`)) return
    setRelations((rs) => rs.filter((r) => r.a !== name && r.b !== name))
    setCards(({ [name]: _, ...rest }) => rest)
    setPositions(({ [name]: _, ...rest }) => rest)
    setSelected(null)
    queue(`card:${c.id}`, () => ({ type: 'card.delete', id: c.id, rev: cardRev(name, c.id) ?? c.rev }))
  }
  const uploadPhoto = async (name: string, file: File) => {
    if (!snap) return
    const blob = await shrink(file)
    const res = await busy(api.savePhoto(snap.id, name, blob))
    if (res) setCards((prev) => ({ ...prev, [name]: { ...(prev[name] ?? emptyCard(name)), photoVersion: res.photoVersion } }))
  }
  const removePhoto = (name: string) => {
    if (!snap) return
    setCards((prev) => ({ ...prev, [name]: { ...prev[name], photoVersion: null } }))
    busy(api.deletePhoto(snap.id, name))
  }
  /** 놓았을 때만 저장한다. 마지막으로 받은 위치가 최종 (rev 없음). */
  const onMove = (name: string, p: Point) => {
    setPositions((prev) => ({ ...prev, [name]: p }))
    const id = cards[name]?.id
    if (id) send({ type: 'position.set', id, x: p.x, y: p.y })
  }
  /** 끄는 중에는 다른 멤버 화면에만 보인다 (저장하지 않음) */
  const onDragging = (name: string, p: Point) => {
    const id = cards[name]?.id
    if (snap && id) live.sendDrag(snap.id, id, p.x, p.y)
  }
  const relayout = async () => {
    if (!snap) return
    placeRef.current = true
    await send({ type: 'position.clear', snapshotId: snap.id })
    setFitKey((k) => k + 1)
  }

  // ---- 소속 ----
  const affRev = (id: number) => workRef.current?.affiliations.find((a) => a.id === id)?.rev
  const addAffiliation = async (name: string): Promise<Affiliation> => {
    const e = await send({ type: 'affiliation.add', name })
    if (!e) throw new Error('소속을 만들지 못했어요.')
    return e.data as Affiliation
  }
  const renameAffiliation = (id: number, name: string) => {
    setWork((w) => w && { ...w, affiliations: w.affiliations.map((x) => (x.id === id ? { ...x, name } : x)) })
    queue(`affiliation:${id}`, () => {
      const rev = affRev(id)
      return rev == null ? null : { type: 'affiliation.update', id, rev, name }
    })
  }
  const deleteAffiliation = (a: Affiliation) => {
    if (!window.confirm(`"${a.name}" 소속을 지울까요? 이 작품의 모든 시점에서 붙어 있던 인물에게서도 빠져요.`)) return
    setWork((w) => w && { ...w, affiliations: w.affiliations.filter((x) => x.id !== a.id) })
    setCards((prev) =>
      Object.fromEntries(Object.entries(prev).map(([n, c]) => [n, { ...c, affiliations: c.affiliations.filter((x) => x !== a.id) }])),
    )
    if (activeAff === a.id) setActiveAff(null)
    queue(`affiliation:${a.id}`, () => ({ type: 'affiliation.delete', id: a.id, rev: affRev(a.id) ?? a.rev }))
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
        setActionError(errText(e))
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
    const e = await send({ type: 'snapshot.add', name, copyFrom: snap.id, episode })
    if (e) await switchSnapshot(e.data.id)
  }
  const renameSnapshot = (name: string, episode: number | null) => {
    if (!work || !snap) return
    const id = snap.id
    setSnap({ ...snap, name, episode })
    setWork({ ...work, snapshots: work.snapshots.map((s) => (s.id === id ? { ...s, name, episode } : s)) })
    queue(`snapshot:${id}`, () => {
      const rev = workRef.current?.snapshots.find((s) => s.id === id)?.rev ?? snapRef.current?.rev
      return rev == null ? null : { type: 'snapshot.update', id, rev, name, episode, clearEpisode: episode === null }
    })
  }

  const resolveConflict = (mine: boolean) => {
    const c = conflict
    setConflict(null)
    if (c && mine) send({ ...c.op, rev: c.theirs.rev } as Op)
  }

  const doExport = async (photos: boolean) => {
    setExportAsk(false)
    if (!work || !snap) return
    setExporting(true)
    try {
      await exportPng({ people, boxes: boxesRef.current, relations, colorAll, workTitle: work.title, snap, photos })
    } catch (e) {
      setActionError(`이미지를 만들지 못했어요: ${errText(e)}`)
    } finally {
      setExporting(false)
    }
  }

  // "저장됨"은 실시간 연결이 살아 있고 보낼 것이 없을 때만 (정책 5장)
  const time = savedAt?.toLocaleTimeString('ko-KR', { hour: 'numeric', minute: '2-digit' })
  const offline = live.state === 'offline' || live.state === 'connecting'
  const saveText =
    live.state === 'connecting'
      ? '연결 중…'
      : live.state === 'offline'
        ? '연결 끊김 · 다시 연결하는 중…'
        : pending > 0
          ? '저장 중…'
          : failed
            ? '저장 실패'
            : time
              ? `마지막 저장 ${time}`
              : '저장됨'
  const others = live.who.filter((n) => n !== user?.username)
  const selCard = selected ? (cards[selected] ?? emptyCard(selected)) : null
  const activeAffName = affiliations.find((a) => a.id === activeAff)?.name
  const loners = names.filter((n) => !relations.some((r) => r.a === n || r.b === n))

  return (
    <div className="app">
      <Header
        work={work}
        snap={snap}
        saveText={saveText}
        saveError={failed || (offline && live.state !== 'connecting')}
        others={others}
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
      {conflict && <ConflictDialog conflict={conflict} onMine={() => resolveConflict(true)} onTheirs={() => resolveConflict(false)} />}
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
              onDrag={onDragging}
              draggable={canEdit && live.state !== 'ended'}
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
        {work && !canEdit && (
          <ViewPanel owner={work.owner} relations={relations} selected={selCard} signedIn={!!user} admin={work.role === 'admin'} />
        )}
        {work && work.role === 'admin' && <AdminPanel mapId={work.id} card={selCard} />}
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
            onAdd={(n) => addAffiliation(n).catch(() => undefined)}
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
