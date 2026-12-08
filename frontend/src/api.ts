import type { Affiliation, Card, HomeData, Point, Relation, SnapshotDetail, WorkDetail, WorkSummary } from './types'

async function call<T>(method: string, url: string, body?: unknown, raw?: Blob): Promise<T> {
  const res = await fetch(url, {
    method,
    headers: raw ? { 'Content-Type': raw.type } : body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: raw ?? (body === undefined ? undefined : JSON.stringify(body)),
  })
  if (!res.ok) {
    let msg = `${method} ${url} 실패 (${res.status})`
    try {
      const j = await res.json()
      if (j?.message || j?.detail) msg = j.message ?? j.detail
    } catch {
      /* 본문이 JSON이 아니면 기본 메시지 */
    }
    throw new Error(msg)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

const q = (name: string) => `name=${encodeURIComponent(name)}`

export type CardUpdate = Pick<Card, 'name' | 'description' | 'badges' | 'main' | 'affiliations'>

export const api = {
  home: () => call<HomeData>('GET', '/api/home'),
  works: (q?: string) => call<WorkSummary[]>('GET', q?.trim() ? `/api/works?q=${encodeURIComponent(q.trim())}` : '/api/works'),
  work: (id: number) => call<WorkDetail>('GET', `/api/works/${id}`),
  createWork: (title: string, genre?: string | null) => call<WorkDetail>('POST', '/api/works', { title, genre: genre?.trim() || null }),
  renameWork: (id: number, title: string) => call<WorkDetail>('PATCH', `/api/works/${id}`, { title }),
  /** 장르 바꾸기. 빈 글자면 장르를 지운다. */
  setGenre: (id: number, genre: string) => call<WorkDetail>('PATCH', `/api/works/${id}`, { genre: genre.trim() }),

  createSnapshot: (workId: number, name: string, copyFrom: number | null) =>
    call<{ id: number; name: string }>('POST', `/api/works/${workId}/snapshots`, { name, copyFrom }),
  renameSnapshot: (id: number, name: string) => call<{ id: number; name: string }>('PATCH', `/api/snapshots/${id}`, { name }),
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

  addAffiliation: (workId: number, name: string) => call<Affiliation>('POST', `/api/works/${workId}/affiliations`, { name }),
  renameAffiliation: (id: number, name: string) => call<Affiliation>('PATCH', `/api/affiliations/${id}`, { name }),
  deleteAffiliation: (id: number) => call<void>('DELETE', `/api/affiliations/${id}`),
}
