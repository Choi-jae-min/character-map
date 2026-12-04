export type CategoryId = 'ally' | 'foe' | 'love' | 'fam' | 'etc'
export type Direction = 'one' | 'both' | 'none'

export interface Relation {
  a: string
  b: string
  kind: Direction
  cat: CategoryId
  label: string
}

export interface Parsed {
  names: string[]
  relations: Relation[]
  badLines: number[]
}

export interface Card {
  name: string
  x: number | null
  y: number | null
  description: string | null
  badges: string | null
}

export interface SnapshotDetail {
  id: number
  workId: number
  name: string
  relationsText: string
  cards: Card[]
}

export interface WorkDetail {
  id: number
  title: string
  snapshots: { id: number; name: string }[]
}

export type Point = { x: number; y: number }
