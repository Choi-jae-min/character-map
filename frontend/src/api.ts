import type { Affiliation, Card, HomeData, MapBrief, MapDetail, Members, Point, Relation, SnapshotDetail, SnapshotInfo, Visibility, WorkInfo, WorkPage, WorkSummary } from './types'

/** 서버 오류. code는 화면이 구분할 짧은 코드 (LOGIN_REQUIRED, EMAIL_UNVERIFIED, TOO_MANY …). */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code: string | null,
  ) {
    super(message)
  }
}

/** 서버가 준 CSRF 토큰 (XSRF-TOKEN 쿠키). 바꾸는 요청마다 X-XSRF-TOKEN 머리글로 돌려보낸다. */
function csrfToken(): string | null {
  const c = document.cookie.split('; ').find((x) => x.startsWith('XSRF-TOKEN='))
  return c ? decodeURIComponent(c.slice('XSRF-TOKEN='.length)) : null
}

let readOnly = false

/**
 * 읽기 전용(공개 관계도를 보는 비멤버): 바꾸는 요청은 서버로 보내지 않는다.
 * 화면이 편집 버튼을 숨기지만, 자동 배치처럼 저절로 저장하려는 곳도 여기서 막힌다.
 */
export function setReadOnly(on: boolean) {
  readOnly = on
}

export async function call<T>(method: string, url: string, body?: unknown, raw?: Blob): Promise<T> {
  if (readOnly && method !== 'GET' && !url.startsWith('/api/auth/')) throw new ApiError('읽기 전용이에요.', 0, 'READ_ONLY')
  const headers: Record<string, string> = {}
  if (raw) headers['Content-Type'] = raw.type
  else if (body !== undefined) headers['Content-Type'] = 'application/json'
  const token = method === 'GET' ? null : csrfToken()
  if (token) headers['X-XSRF-TOKEN'] = token
  const res = await fetch(url, {
    method,
    headers,
    credentials: 'same-origin',
    body: raw ?? (body === undefined ? undefined : JSON.stringify(body)),
  })
  if (!res.ok) {
    let msg = `${method} ${url} 실패 (${res.status})`
    let code: string | null = null
    try {
      const j = await res.json()
      if (j?.message || j?.detail) msg = j.message ?? j.detail
      code = j?.code ?? null
    } catch {
      /* 본문이 JSON이 아니면 기본 메시지 */
    }
    throw new ApiError(msg, res.status, code)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

const q = (name: string) => `name=${encodeURIComponent(name)}`

export type CardUpdate = Pick<Card, 'name' | 'description' | 'badges' | 'main' | 'affiliations'>

export const api = {
  home: () => call<HomeData>('GET', '/api/home'),
  works: (q?: string) => call<WorkSummary[]>('GET', q?.trim() ? `/api/works?q=${encodeURIComponent(q.trim())}` : '/api/works'),
  createWork: (title: string, genre?: string | null) => call<WorkInfo>('POST', '/api/works', { title, genre: genre?.trim() || null }),
  renameWork: (id: number, title: string) => call<WorkInfo>('PATCH', `/api/works/${id}`, { title }),
  /** 장르 바꾸기. 빈 글자면 장르를 지운다. */
  setGenre: (id: number, genre: string) => call<WorkInfo>('PATCH', `/api/works/${id}`, { genre: genre.trim() }),

  /** 작품 페이지 (전체 공개 관계도, 시점 이름·회차만) */
  workPage: (id: number) => call<WorkPage>('GET', `/api/works/${id}/maps`),

  map: (id: number) => call<MapDetail>('GET', `/api/maps/${id}`),
  /** 확인 창용: 작품 이름과 시점 이름·회차만 */
  brief: (id: number) => call<MapBrief>('GET', `/api/maps/${id}/brief`),
  createMap: (workId: number) => call<MapDetail>('POST', '/api/maps', { workId }),
  setVisibility: (id: number, visibility: Visibility) => call<MapDetail>('PATCH', `/api/maps/${id}`, { visibility }),
  deleteMap: (id: number) => call<void>('DELETE', `/api/maps/${id}`),
  members: (id: number) => call<Members>('GET', `/api/maps/${id}/members`),
  /** 작성자가 내보내기, 또는 본인이 나가기 */
  removeMember: (id: number, accountId: number) => call<void>('DELETE', `/api/maps/${id}/members/${accountId}`),
  invite: (id: number, email: string) => call<Members['invites'][number]>('POST', `/api/maps/${id}/invites`, { email }),
  cancelInvite: (inviteId: number) => call<void>('DELETE', `/api/invites/${inviteId}`),

  createSnapshot: (mapId: number, name: string, copyFrom: number | null, episode: number | null) =>
    call<SnapshotInfo>('POST', `/api/maps/${mapId}/snapshots`, { name, copyFrom, episode }),
  /** 시점 이름·회차 바꾸기. episode가 null이면 회차를 비운다. */
  updateSnapshot: (id: number, name: string, episode: number | null) =>
    call<SnapshotInfo>('PATCH', `/api/snapshots/${id}`, { name, episode, clearEpisode: episode === null }),
  snapshot: (id: number) => call<SnapshotDetail>('GET', `/api/snapshots/${id}`),
  saveText: (id: number, relationsText: string) => call<void>('PUT', `/api/snapshots/${id}/text`, { relationsText }),
  saveRelations: (id: number, relations: Relation[]) => call<void>('PUT', `/api/snapshots/${id}/relations`, relations),

  saveCard: (id: number, card: CardUpdate) => call<Card>('PUT', `/api/snapshots/${id}/cards`, card),
  deleteCard: (id: number, name: string) => call<void>('DELETE', `/api/snapshots/${id}/cards?${q(name)}`),
  savePositions: (id: number, positions: Record<string, Point>) =>
    call<void>('PUT', `/api/snapshots/${id}/positions`, Object.entries(positions).map(([name, p]) => ({ name, ...p }))),
  clearPositions: (id: number) => call<void>('DELETE', `/api/snapshots/${id}/positions`),
  savePhoto: (id: number, name: string, blob: Blob) =>
    call<{ photoVersion: number }>('PUT', `/api/snapshots/${id}/photo?${q(name)}`, undefined, blob),
  deletePhoto: (id: number, name: string) => call<void>('DELETE', `/api/snapshots/${id}/photo?${q(name)}`),
  photoUrl: (id: number, name: string, v: number) => `/api/snapshots/${id}/photo?${q(name)}&v=${v}`,

  addAffiliation: (mapId: number, name: string) => call<Affiliation>('POST', `/api/maps/${mapId}/affiliations`, { name }),
  renameAffiliation: (id: number, name: string) => call<Affiliation>('PATCH', `/api/affiliations/${id}`, { name }),
  deleteAffiliation: (id: number) => call<void>('DELETE', `/api/affiliations/${id}`),
}

/** 새 작품과 그 작품의 첫 관계도를 만든다. 관계도 id를 돌려준다. */
export async function createWorkAndMap(title: string, genre?: string | null): Promise<number> {
  const w = await api.createWork(title, genre)
  return (await api.createMap(w.id)).id
}

/** "1부 끝 기준 · 120화까지" */
export const snapLabel = (s: { name: string; episode: number | null }) =>
  `${s.name} 기준${s.episode != null ? ` · ${s.episode}화까지` : ''}`
