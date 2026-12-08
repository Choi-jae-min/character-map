import { useMemo } from 'react'
import { LabelPill, LineSvg } from '../components/LineEdge'
import { PersonCard, type PersonView } from '../components/PersonCard'
import { layoutLines, type Box } from '../geometry'
import { buildLooks } from '../look'
import type { Mode } from '../palette'
import type { Relation } from '../types'

// 장식용 관계도. 관계도 화면과 같은 인물 카드·관계선·이름표 컴포넌트로 그린다 (직접 지어낸 예시, 정책 2장).
const W = 560
const H = 400
type P = { name: string; aff: string; badge: string; x: number; y: number; main?: boolean }
const PEOPLE: P[] = [
  { name: '이서하', aff: '아카데미', badge: '주인공', x: 160, y: 150, main: true },
  { name: '카엘', aff: '기사단', badge: '기사', x: 20, y: 298 },
  { name: '마르센 공작', aff: '공작가', badge: '흑막', x: 340, y: 298 },
  { name: '레아', aff: '공작가', badge: '', x: 360, y: 20 },
  { name: '백무현', aff: '흑검문', badge: '사망', x: 20, y: 20 },
]
const RELATIONS: Relation[] = [
  { a: '카엘', b: '이서하', kind: 'one', label: '짝사랑', color: 'pink', starred: true, status: 'open' },
  { a: '마르센 공작', b: '이서하', kind: 'one', label: '원수', color: 'red', starred: true, status: 'open' },
  { a: '레아', b: '이서하', kind: 'both', label: '비밀 연인', color: 'pink', starred: false, status: 'secret' },
  { a: '백무현', b: '이서하', kind: 'one', label: '스승', color: 'teal', starred: false, status: 'open' },
]
const NO_FOCUS = { hover: null, selected: null, members: null }

export function HeroMap({ mode }: { mode: Mode }) {
  const people = useMemo<PersonView[]>(
    () =>
      PEOPLE.map((p, i) => ({
        name: p.name,
        photoUrl: null,
        affs: [{ id: i, name: p.aff }],
        badges: p.badge ? [p.badge] : [],
        main: !!p.main,
        dead: p.badge === '사망',
        dim: false,
        picked: false,
      })),
    [],
  )
  const looks = useMemo(() => {
    const boxes: Record<string, Box> = {}
    for (const p of PEOPLE) boxes[p.name] = { x: p.x, y: p.y, w: p.main ? 236 : 200, h: p.main ? 76 : 62 }
    return buildLooks(layoutLines(RELATIONS, boxes), RELATIONS, mode, false, NO_FOCUS)
  }, [mode])
  return (
    <div className="hero-map" aria-hidden="true">
      <div className="hero-map-inner" style={{ width: W, height: H }}>
        <svg style={{ position: 'absolute', left: 0, top: 0, overflow: 'visible' }} width={1} height={1}>
          {looks.map((l, i) => (
            <LineSvg key={i} look={l} />
          ))}
        </svg>
        {people.map((p, i) => (
          <div key={p.name} style={{ position: 'absolute', left: PEOPLE[i].x, top: PEOPLE[i].y }}>
            <PersonCard p={p} />
          </div>
        ))}
        {looks
          .flatMap((l) => l.labels)
          .map((l) => (
            <LabelPill key={l.rel} l={l} />
          ))}
        <span className="pill hero-pill">1부 끝 기준</span>
      </div>
    </div>
  )
}
