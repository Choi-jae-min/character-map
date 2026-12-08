// 메인(둘러보기) 화면의 예시 데이터. 공유·좋아요 기능이 생기면 서버 데이터로 바꾼다.
// 작품과 숫자는 모두 지어낸 것이다.
export type Slot = 'blue' | 'pink' | 'red' | 'purple' | 'teal' | 'yellow' | 'green' | 'orange'

const P = (f: string) => `/portraits/${f}.webp`
export const IMG = {
  seoha: P('seoha'), kael: P('kael'), marsen: P('marsen'), doyun: P('doyun'), lea: P('lea'), muhyun: P('muhyun'), chaerin: P('chaerin'),
  commoner: P('m-commoner'), archer: P('m-archer'), farmer: P('m-farmer'), fknight: P('f-knight'), maid: P('f-maid'), priestess: P('f-priestess'), ffarmer: P('f-farmer'),
}

/** 미니 관계도: 가운데 1명 + 둘레 4명. rels는 [from, to, 색(없으면 회색), 점선] */
export interface Mini {
  faces: string[]
  rels: [number, number, Slot | null, boolean?][]
}

export interface PopularMap {
  title: string
  kind: '소설' | '웹툰'
  maps: number
  saves: number
  likes: number
  badge?: string
  mini: Mini
}

export const POPULAR: PopularMap[] = [
  { title: '몰락 영애의 서기관 일지', kind: '소설', maps: 3, saves: 6841, likes: 24903, badge: '실시간 1위',
    mini: { faces: [IMG.seoha, IMG.kael, IMG.marsen, IMG.doyun, IMG.lea], rels: [[1, 0, 'pink'], [2, 0, 'red'], [3, 2, 'purple'], [4, 3, 'pink', true]] } },
  { title: '흑검문 막내 제자', kind: '웹툰', maps: 5, saves: 4927, likes: 17205, badge: '급상승',
    mini: { faces: [IMG.archer, IMG.muhyun, IMG.kael, IMG.chaerin, IMG.farmer], rels: [[1, 0, 'teal'], [2, 0, null], [3, 0, 'blue'], [4, 1, 'red']] } },
  { title: '회귀한 탑의 관리자', kind: '소설', maps: 2, saves: 4118, likes: 13769, badge: '인기 유지',
    mini: { faces: [IMG.doyun, IMG.priestess, IMG.marsen, IMG.fknight, IMG.commoner], rels: [[1, 0, 'blue'], [2, 0, 'red'], [3, 0, null], [4, 0, 'green']] } },
  { title: '계약 결혼의 조건', kind: '웹툰', maps: 4, saves: 3602, likes: 11488,
    mini: { faces: [IMG.lea, IMG.marsen, IMG.maid, IMG.kael, IMG.seoha], rels: [[1, 0, 'pink'], [2, 0, null], [3, 1, 'red'], [4, 0, 'purple', true]] } },
]

export interface Book {
  title: string
  img: string
  color: Slot
  maps: number
}
export const NOVELS: Book[] = [
  { title: '몰락 영애의 서기관 일지', img: IMG.seoha, color: 'blue', maps: 10 },
  { title: '흑검문 막내 제자', img: IMG.archer, color: 'teal', maps: 20 },
  { title: '회귀한 탑의 관리자', img: IMG.doyun, color: 'purple', maps: 7 },
  { title: '별이 지는 제국', img: IMG.marsen, color: 'red', maps: 14 },
  { title: '도서관의 유령', img: IMG.priestess, color: 'yellow', maps: 18 },
]
export const WEBTOONS: Book[] = [
  { title: '계약 결혼의 조건', img: IMG.lea, color: 'pink', maps: 5 },
  { title: '기사단장의 비밀', img: IMG.kael, color: 'blue', maps: 3 },
  { title: '마녀의 정원', img: IMG.seoha, color: 'green', maps: 18 },
  { title: '여기사 엘레나', img: IMG.fknight, color: 'purple', maps: 11 },
  { title: '궁수 소녀', img: IMG.chaerin, color: 'orange', maps: 20 },
]

export const UPDATES = [
  { img: IMG.seoha, title: '몰락 영애의 서기관 일지', tag: '시점 추가', color: 'blue' as Slot, desc: '2부 끝 시점 추가', when: '2시간 전' },
  { img: IMG.kael, title: '기사단장의 비밀', tag: '새 관계도', color: 'pink' as Slot, desc: '인물 9명 관계도 만듦', when: '3시간 전' },
  { img: IMG.archer, title: '흑검문 막내 제자', tag: '관계 수정', color: 'purple' as Slot, desc: '배신 관계 2개 추가', when: '5시간 전' },
  { img: IMG.lea, title: '계약 결혼의 조건', tag: '인물 추가', color: 'teal' as Slot, desc: '인물 2명 추가', when: '7시간 전' },
]

export const COLLECTIONS = [
  { title: '복잡하게 얽힌 왕실 드라마', desc: '권력, 혈연, 그리고 숨은 관계', maps: 18, img: IMG.marsen, color: 'red' as Slot },
  { title: '삼각관계 집중 탐구', desc: '누구를 선택할까? 설레는 관계들', maps: 14, img: IMG.lea, color: 'pink' as Slot },
  { title: '스승과 제자', desc: '사제 관계가 중심인 무협·판타지', maps: 11, img: IMG.muhyun, color: 'teal' as Slot },
]

export const KEYWORDS = ['삼각관계', '계약관계', '라이벌', '사제관계', '가족', '정략결혼', '배신']
