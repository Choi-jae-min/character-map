import type { Direction, RelStatus } from '../types'

/**
 * 한 줄 단위 연산 (POST /api/maps/{id}/ops, 정책 5장).
 * 고치기·지우기는 내가 보던 rev를 같이 보낸다. 그사이 다른 사람이 고쳤으면 409 CONFLICT.
 * 위치(position.set)는 rev 없이 마지막 값이 이긴다.
 */
export type Op =
  | { type: 'relation.add'; snapshotId: number; a: string; b: string; kind: Direction; label: string; color: string | null; starred: boolean; status: RelStatus }
  | ({ type: 'relation.update'; id: number; rev: number } & Partial<{ a: string; b: string; kind: Direction; label: string; color: string; starred: boolean; status: RelStatus }>)
  | { type: 'relation.delete'; id: number; rev: number }
  | { type: 'card.add'; snapshotId: number; name: string }
  | ({ type: 'card.update'; id: number; rev: number } & Partial<{ description: string; badges: string; main: boolean; clearMain: boolean; affiliations: number[] }>)
  | { type: 'card.delete'; id: number; rev: number }
  | { type: 'position.set'; id: number; x: number; y: number }
  | { type: 'position.clear'; snapshotId: number }
  | { type: 'affiliation.add'; name: string }
  | { type: 'affiliation.update'; id: number; rev: number; name: string }
  | { type: 'affiliation.delete'; id: number; rev: number }
  | { type: 'snapshot.add'; name: string; copyFrom: number | null; episode: number | null }
  | { type: 'snapshot.update'; id: number; rev: number; name?: string; episode?: number | null; clearEpisode?: boolean; clearText?: boolean }

export type OpType = Op['type'] | 'photo.set' | 'photo.delete'

/** 저장이 끝난 연산. HTTP 응답과 실시간 알림이 같은 모양이다. */
export interface OpEvent {
  t: 'op'
  seq: number
  type: OpType
  by: string
  clientOpId: string | null
  snapshotId: number | null
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  data: any
}

/** 다른 멤버가 끌고 있는 카드 위치 (저장하지 않는 값) */
export interface DragEvent {
  t: 'drag'
  by: string
  snapshotId: number
  id: number
  x: number
  y: number
}

/** 놓친 연산들. reload면 너무 많거나 빠진 게 있어 전체를 다시 불러와야 한다. */
export interface Replay {
  seq: number
  reload: boolean
  ops: OpEvent[]
}
