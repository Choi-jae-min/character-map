import type { DemoPerson, DemoRel } from './DemoMap'

// 예시 작품(지어낸 이야기)의 시점별 관계. 백엔드 예시 데이터(SampleData)와 같은 인물을 쓴다.
export const PEOPLE: DemoPerson[] = [
  { n: '이서하', x: 355, y: 250, main: true, badge: '주인공' },
  { n: '카엘', x: 150, y: 120, main: true, badge: '기사' },
  { n: '마르센 공작', x: 570, y: 110, main: true, badge: '흑막' },
  { n: '이도윤', x: 560, y: 390 },
  { n: '레아', x: 720, y: 260 },
  { n: '백무현', x: 150, y: 390, badge: '검술 스승' },
  { n: '윤채린', x: 345, y: 460 },
]

export interface Stop {
  id: string
  name: string
  ep: string
  note: string
  people: DemoPerson[]
  rels: DemoRel[]
}

const base: DemoRel[] = [
  { a: '마르센 공작', b: '이서하', k: 'one', l: '원수', c: 'red', bend: -0.1 },
  { a: '이서하', b: '이도윤', k: 'both', l: '남매', bend: -0.12 },
  { a: '윤채린', b: '이서하', k: 'both', l: '친구', bend: 0.12 },
  { a: '마르센 공작', b: '레아', k: 'one', l: '아버지', bend: 0.15 },
]

export const STOPS: Stop[] = [
  {
    id: 'p1-mid',
    name: '1부 중반',
    ep: '40화',
    note: '카엘은 아직 계약으로 묶인 호위 기사예요.',
    people: PEOPLE,
    rels: [
      { a: '카엘', b: '이서하', k: 'both', l: '계약 호위', c: 'blue', bend: 0.18 },
      ...base,
      { a: '이도윤', b: '마르센 공작', k: 'one', l: '충성', bend: 0.15, lx: -20 },
      { a: '백무현', b: '이서하', k: 'one', l: '스승', c: 'teal', bend: -0.12 },
    ],
  },
  {
    id: 'p1-end',
    name: '1부 끝',
    ep: '82화',
    note: '스승 백무현이 죽고, 이도윤과 레아의 비밀이 드러나요.',
    people: PEOPLE.map((p) => (p.n === '백무현' ? { ...p, badge: '사망', dead: true } : p)),
    rels: [
      { a: '카엘', b: '이서하', k: 'one', l: '짝사랑', c: 'pink', bend: 0.18 },
      ...base,
      { a: '이도윤', b: '마르센 공작', k: 'one', l: '충성', bend: 0.15, lx: -20 },
      { a: '레아', b: '이도윤', k: 'both', l: '비밀 연인', c: 'pink', secret: true, bend: -0.12 },
      { a: '백무현', b: '이서하', k: 'one', l: '스승', ended: true, bend: -0.12 },
    ],
  },
  {
    id: 'p2-end',
    name: '2부 끝',
    ep: '160화',
    note: '카엘과 서하는 연인이 되고, 이도윤은 공작을 배신해요.',
    people: PEOPLE.map((p) => (p.n === '백무현' ? { ...p, badge: '사망', dead: true } : p)),
    rels: [
      { a: '카엘', b: '이서하', k: 'both', l: '연인', c: 'pink', bend: 0.18 },
      ...base,
      { a: '이도윤', b: '마르센 공작', k: 'one', l: '배신', c: 'purple', bend: 0.15, lx: -20 },
      { a: '레아', b: '이도윤', k: 'both', l: '연인', c: 'pink', bend: -0.12 },
      { a: '백무현', b: '이서하', k: 'one', l: '스승', ended: true, bend: -0.12 },
    ],
  },
]
