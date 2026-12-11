import type { HomeData, MapBrief, MapDetail, Members, SnapshotDetail, Visibility, WorkInfo, WorkPage, WorkSummary } from './types'
import type { Op, OpEvent, Replay } from './live/ops'

/** 서버 오류. code는 화면이 구분할 짧은 코드 (LOGIN_REQUIRED, EMAIL_UNVERIFIED, TOO_MANY …). */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly code: string | null,
    /** 오류 본문 전체 (409 충돌의 mine·theirs·by 등) */
    readonly body: Record<string, unknown> = {},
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
  // 읽기 전용 화면에서도 로그인·로그아웃과 운영자 강제 삭제(/api/admin)는 보낸다. 서버가 다시 권한을 본다.
  if (readOnly && method !== 'GET' && !url.startsWith('/api/auth/') && !url.startsWith('/api/admin/')) throw new ApiError('읽기 전용이에요.', 0, 'READ_ONLY')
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
    let body: Record<string, unknown> = {}
    try {
      const j = await res.json()
      if (j?.message || j?.detail) msg = j.message ?? j.detail
      code = j?.code ?? null
      body = j ?? {}
    } catch {
      /* 본문이 JSON이 아니면 기본 메시지 */
    }
    throw new ApiError(msg, res.status, code, body)
  }
  // 202·204처럼 본문 없이 끝나는 응답도 있다
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}

const q = (name: string) => `name=${encodeURIComponent(name)}`

const newOpId = () => crypto.randomUUID()

export const api = {
  home: () => call<HomeData>('GET', '/api/home'),
  works: (q?: string) => call<WorkSummary[]>('GET', q?.trim() ? `/api/works?q=${encodeURIComponent(q.trim())}` : '/api/works'),
  createWork: (title: string, genre?: string | null) => call<WorkInfo>('POST', '/api/works', { title, genre: genre?.trim() || null }),
  /** 장르 바꾸기. 빈 글자면 장르를 지운다. */

  /** 작품 페이지 (전체 공개 관계도, 시점 이름·회차만) */
  workPage: (id: number) => call<WorkPage>('GET', `/api/works/${id}/maps`),
  updateWork: (id: number, title: string, genre: string) =>
    call<WorkInfo>('PATCH', `/api/works/${id}`, { title, genre: genre.trim() }),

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

  snapshot: (id: number) => call<SnapshotDetail>('GET', `/api/snapshots/${id}`),

  /** 한 줄 단위 고치기 (정책 5장). clientOpId는 여기서 붙인다. 다시 보낼 때는 같은 번호를 쓴다. */
  op: (mapId: number, op: Op, clientOpId: string = newOpId()) =>
    call<OpEvent>('POST', `/api/maps/${mapId}/ops`, { ...op, clientOpId }),
  /** after 다음 연산들 (연결이 끊겼던 동안) */
  opsSince: (mapId: number, after: number) => call<Replay>('GET', `/api/maps/${mapId}/ops?after=${after}`),

  savePhoto: (id: number, name: string, blob: Blob) =>
    call<{ photoVersion: number }>('PUT', `/api/snapshots/${id}/photo?${q(name)}`, undefined, blob),
  deletePhoto: (id: number, name: string) => call<void>('DELETE', `/api/snapshots/${id}/photo?${q(name)}`),
  photoUrl: (id: number, name: string, v: number) => `/api/snapshots/${id}/photo?${q(name)}&v=${v}`,
}

/** 새 작품과 그 작품의 첫 관계도를 만든다. 관계도 id를 돌려준다. */
export async function createWorkAndMap(title: string, genre?: string | null): Promise<number> {
  const w = await api.createWork(title, genre)
  return (await api.createMap(w.id)).id
}

/** "1부 끝 기준 · 120화까지" */
export const snapLabel = (s: { name: string; episode: number | null }) =>
  `${s.name} 기준${s.episode != null ? ` · ${s.episode}화까지` : ''}`
