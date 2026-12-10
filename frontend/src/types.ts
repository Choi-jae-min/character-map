export type Direction = 'one' | 'both' | 'none'
export type RelStatus = 'open' | 'secret' | 'ended'

/** 관계 한 줄. color는 색 이름(슬롯) 또는 직접 고른 "#rrggbb". */
export interface Relation {
  a: string
  b: string
  kind: Direction
  label: string
  color: string | null
  starred: boolean
  status: RelStatus
}

/** 서버에 저장된 줄: 고정 id와 고친 번호(rev). 고칠 때 rev를 같이 보내 충돌을 알아챈다 (정책 5장). */
export interface Saved {
  id: number
  rev: number
}

export type RelationRow = Relation & Saved

export interface Card extends Saved {
  name: string
  x: number | null
  y: number | null
  description: string | null
  badges: string | null
  /** 주요 인물 직접 표시. null이면 자동. */
  main: boolean | null
  affiliations: number[]
  photoVersion: number | null
}

export interface Affiliation {
  id: number
  rev: number
  name: string
}

/** 시점 이름과 몇 화까지 (없으면 null). */
export interface SnapshotInfo {
  id: number
  name: string
  episode: number | null
  rev?: number
}

export interface SnapshotDetail {
  id: number
  rev: number
  mapId: number
  name: string
  episode: number | null
  relationsText: string
  relations: RelationRow[]
  cards: Card[]
  labelColors: Record<string, string>
}

export type Visibility = 'private' | 'public'

/**
 * 지금 보는 사람의 역할 (정책 5장 권한 표). viewer는 공개 관계도를 읽기만 하는 비멤버.
 * admin은 운영자: 작성자·멤버여도 모든 관계도를 읽기만 하고, 강제 삭제만 할 수 있다 (2026-12-10 결정).
 */
export type Role = 'owner' | 'editor' | 'viewer' | 'admin'

/** 고칠 수 있는 역할 (작성자·공동작업자). 운영자는 어떤 경우에도 고치지 못한다. */
export const canEditRole = (r: Role | undefined | null) => r === 'owner' || r === 'editor'

/** 관계도 하나: 가리키는 작품, 작성자, 공개 범위, 시점·소속 목록. hidden은 신고로 내린 사유. */
export interface MapDetail {
  id: number
  workId: number
  title: string
  genre: string | null
  owner: string
  visibility: Visibility
  version: number
  role: Role
  hidden: string | null
  snapshots: SnapshotInfo[]
  affiliations: Affiliation[]
}

/** 공개 열람 확인 창에 필요한 것만 (정책 8장): 작품 이름, 시점 이름·회차. */
export interface MapBrief {
  id: number
  workId: number
  title: string
  role: Role
  snapshots: SnapshotInfo[]
}

/** 관계도 멤버 (정책 5장). invites는 작성자에게만 온다. max는 작성자 포함 정원. */
export interface Members {
  owner: { id: number; username: string }
  editors: { id: number; username: string }[]
  invites: { id: number; username: string; expiresAt: string }[]
  max: number
}

/** 작품 페이지: 전체 공개 관계도마다 시점 이름·회차만. canEdit은 작품 주인·공동작업자일 때만 true (운영자는 false). */
export interface WorkPage {
  work: WorkInfo
  maps: { mapId: number; episode: number | null; snapshots: SnapshotInfo[] }[]
  canEdit: boolean
}

export interface WorkInfo {
  id: number
  title: string
  genre: string | null
}

export type Point = { x: number; y: number }

/** 작품 목록·검색 한 줄. mapCount는 전체 공개 관계도 수. */
export interface WorkSummary {
  id: number
  title: string
  genre: string | null
  mapCount: number
  /** 가장 최근에 고친 공개 관계도의 이름 없는 모양 (정책 8장). 공개 관계도가 없으면 null. */
  thumb: MapThumbData | null
}

/** 관계도 썸네일: 이름 없이 자리와 선만. a·b는 people 순번, color는 별표 관계일 때만. */
export interface MapThumbData {
  people: { x: number | null; y: number | null; main: boolean }[]
  lines: { a: number; b: number; kind: Direction; color: string | null; dashed: boolean }[]
}

/** 홈 "내 관계도" 카드 하나: 관계도와 그 관계도에서 최근에 고친 시점. */
export interface MyMap {
  mapId: number
  workId: number
  title: string
  genre: string | null
  snapshotId: number
  snapshotName: string
  episode: number | null
  people: number
  relations: number
  updatedAt: string
  visibility: Visibility
  owner: string
  hidden: boolean
  thumb: MapThumbData
}

export interface ReceivedInvite {
  id: number
  mapId: number
  title: string
  owner: string
  status: string
  expiresAt: string
}

/** 홈: 내 관계도(작성자), 참여 중(공동작업자), 받은 초대. 비회원이면 비어 있다. */
export interface HomeData {
  stats: { people: number; relations: number; works: number }
  maps: MyMap[]
  joined: MyMap[]
  invites: ReceivedInvite[]
}
