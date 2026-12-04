import type { Point, SnapshotDetail, WorkDetail } from './types'

async function call<T>(method: string, url: string, body?: unknown): Promise<T> {
  const res = await fetch(url, {
    method,
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!res.ok) throw new Error(`${method} ${url} 실패 (${res.status})`)
  return res.status === 204 ? (undefined as T) : res.json()
}

export const api = {
  works: () => call<{ id: number; title: string }[]>('GET', '/api/works'),
  work: (id: number) => call<WorkDetail>('GET', `/api/works/${id}`),
  renameWork: (id: number, title: string) => call<WorkDetail>('PATCH', `/api/works/${id}`, { title }),
  snapshot: (id: number) => call<SnapshotDetail>('GET', `/api/snapshots/${id}`),
  saveText: (id: number, relationsText: string) => call<void>('PUT', `/api/snapshots/${id}/text`, { relationsText }),
  savePositions: (id: number, positions: Record<string, Point>) =>
    call<void>('PUT', `/api/snapshots/${id}/positions`, Object.entries(positions).map(([name, p]) => ({ name, ...p }))),
  clearPositions: (id: number) => call<void>('DELETE', `/api/snapshots/${id}/positions`),
}
