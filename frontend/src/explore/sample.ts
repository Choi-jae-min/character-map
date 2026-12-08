// 메인(둘러보기) 화면의 예시 데이터. 공유·좋아요 기능이 생기면 서버 데이터로 바꾼다.
// 작품, 인물, 숫자는 모두 지어낸 것이다.
export type Slot = 'blue' | 'pink' | 'red' | 'purple' | 'teal' | 'yellow' | 'green' | 'orange'
export type Kind = '소설' | '웹툰'

const P = (f: string) => `/portraits/${f}.webp`
export const IMG = {
  seoha: P('seoha'), kael: P('kael'), marsen: P('marsen'), doyun: P('doyun'), lea: P('lea'), muhyun: P('muhyun'), chaerin: P('chaerin'),
  commoner: P('m-commoner'), archer: P('m-archer'), farmer: P('m-farmer'), fknight: P('f-knight'), maid: P('f-maid'), priestess: P('f-priestess'), ffarmer: P('f-farmer'),
}

/** 미니 관계도: 가운데 1명 + 둘레 4명. rels는 [from, to, 색(없으면 회색), 점선, 관계 이름] */
export interface Mini {
  faces: string[]
  names?: string[]
  rels: [number, number, Slot | null, boolean?, string?][]
}

/** 관계 한 줄: [from, to, 관계 이름, 색(없으면 회색), 점선(끝난 관계)] — 번호는 작품 인물 순서 */
type Rel = [number, number, string, Slot | null, boolean?]

export interface SampleMap {
  id: string
  point: string // 시점 이름
  author: string
  saves: number
  likes: number
  cast: [number, number, number, number, number] // 미니 관계도에 그릴 인물 5명 (첫 번째가 가운데)
  rels: Rel[]
}

export interface SampleWork {
  slug: string
  title: string
  kind: Kind
  img: string
  color: Slot
  tags: string[]
  summary: string
  people: { name: string; img: string }[]
  maps: SampleMap[]
}

const W = (w: Omit<SampleWork, 'maps'> & { maps: Omit<SampleMap, 'id'>[] }): SampleWork => ({
  ...w,
  maps: w.maps.map((m, i) => ({ ...m, id: `${w.slug}-${i + 1}` })),
})

export const WORKS: SampleWork[] = [
  W({
    slug: 'fallen-lady-scribe', title: '몰락 영애의 서기관 일지', kind: '소설', img: IMG.seoha, color: 'blue',
    tags: ['계약관계', '삼각관계', '배신'],
    summary: '가문이 무너진 영애가 서기관이 되어 공작가의 비밀 장부를 적어 내려가요.',
    people: [
      { name: '이서하', img: IMG.seoha }, { name: '카엘', img: IMG.kael }, { name: '마르센 공작', img: IMG.marsen },
      { name: '이도윤', img: IMG.doyun }, { name: '레아', img: IMG.lea }, { name: '백무현', img: IMG.muhyun },
    ],
    maps: [
      { point: '1부 중반 · 40화', author: '서기관덕후', saves: 2104, likes: 7311, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '계약 호위', 'blue'], [2, 0, '가문의 원수', 'red'], [3, 0, '오빠', null], [4, 3, '약혼', 'pink']] },
      { point: '1부 끝 · 82화', author: '밤샘독자', saves: 6841, likes: 24903, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '짝사랑', 'pink'], [2, 0, '가문의 원수', 'red'], [3, 2, '배신', 'purple'], [4, 3, '약혼', 'pink', true]] },
      { point: '2부 끝 · 160화', author: '정주행중', saves: 3220, likes: 9874, cast: [0, 1, 2, 5, 4],
        rels: [[1, 0, '연인', 'pink'], [2, 0, '원수', 'red'], [3, 0, '스승', 'teal'], [4, 1, '남매', null]] },
    ],
  }),
  W({
    slug: 'black-sword-disciple', title: '흑검문 막내 제자', kind: '소설', img: IMG.archer, color: 'teal',
    tags: ['사제관계', '라이벌'],
    summary: '문파의 막내가 사부의 원수를 쫓으며 강호의 얽힌 인연을 풀어 가요.',
    people: [
      { name: '소운', img: IMG.archer }, { name: '백무현', img: IMG.muhyun }, { name: '혁', img: IMG.kael },
      { name: '윤채린', img: IMG.chaerin }, { name: '노복 갑', img: IMG.farmer },
    ],
    maps: [
      { point: '입문편 · 30화', author: '무협러', saves: 1203, likes: 4410, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '사부', 'teal'], [2, 0, '사형', null], [3, 0, '소꿉친구', 'blue'], [4, 1, '충복', null]] },
      { point: '강호편 · 120화', author: '검기충전', saves: 4927, likes: 17205, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '사부', 'teal'], [2, 0, '라이벌', 'orange'], [3, 0, '동료', 'blue'], [4, 1, '배신', 'purple']] },
    ],
  }),
  W({
    slug: 'tower-regressor', title: '회귀한 탑의 관리자', kind: '소설', img: IMG.doyun, color: 'purple',
    tags: ['라이벌', '배신'],
    summary: '탑이 무너진 날로 돌아간 관리자가 이번에는 아무도 잃지 않으려 해요.',
    people: [
      { name: '서진', img: IMG.doyun }, { name: '성녀 아리아', img: IMG.priestess }, { name: '탑주 벨크', img: IMG.marsen },
      { name: '기사 루나', img: IMG.fknight }, { name: '상인 핀', img: IMG.commoner },
    ],
    maps: [
      { point: '회귀 직후 · 15화', author: '탑돌이', saves: 4118, likes: 13769, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '협력', 'blue'], [2, 0, '배신자', 'red'], [3, 0, '호위', null], [4, 0, '거래', 'green']] },
    ],
  }),
  W({
    slug: 'falling-star-empire', title: '별이 지는 제국', kind: '소설', img: IMG.marsen, color: 'red',
    tags: ['정략결혼', '가족', '배신'],
    summary: '기울어 가는 제국의 황실에서 황녀가 혼인과 왕좌 사이에서 줄을 타요.',
    people: [
      { name: '황제 칼리온', img: IMG.marsen }, { name: '황녀 세라', img: IMG.lea }, { name: '근위대장 렌', img: IMG.kael },
      { name: '궁수 이엘', img: IMG.chaerin }, { name: '시녀 미아', img: IMG.maid },
    ],
    maps: [
      { point: '1권 끝', author: '황실덕질', saves: 2870, likes: 8120, cast: [1, 0, 2, 3, 4],
        rels: [[0, 1, '아버지', null], [2, 1, '정략 약혼', 'pink'], [3, 2, '배신', 'purple'], [4, 1, '충성', 'blue']] },
      { point: '3권 끝', author: '왕좌의독자', saves: 1544, likes: 5032, cast: [1, 0, 2, 3, 4],
        rels: [[0, 1, '적대', 'red'], [2, 1, '연인', 'pink'], [3, 1, '동맹', 'blue'], [4, 0, '첩자', 'purple', true]] },
    ],
  }),
  W({
    slug: 'library-ghost', title: '도서관의 유령', kind: '소설', img: IMG.priestess, color: 'yellow',
    tags: ['삼각관계'],
    summary: '밤마다 도서관에 나타나는 유령과 새로 온 사서의 조용한 이야기예요.',
    people: [
      { name: '사서 노엘', img: IMG.priestess }, { name: '유령 아델', img: IMG.seoha }, { name: '학자 테오', img: IMG.doyun },
      { name: '경비 브란', img: IMG.commoner }, { name: '소녀 리나', img: IMG.ffarmer },
    ],
    maps: [
      { point: '여름 편 · 24화', author: '책벌레', saves: 980, likes: 3301, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '친구', 'yellow'], [2, 0, '짝사랑', 'pink'], [2, 1, '옛 연인', 'pink', true], [4, 3, '조카', null]] },
    ],
  }),
  W({
    slug: 'contract-marriage', title: '계약 결혼의 조건', kind: '웹툰', img: IMG.lea, color: 'pink',
    tags: ['계약관계', '정략결혼', '삼각관계'],
    summary: '1년짜리 계약 결혼, 조건은 서로에게 절대 반하지 않기예요.',
    people: [
      { name: '엘리제', img: IMG.lea }, { name: '대공 레온', img: IMG.marsen }, { name: '하녀 안나', img: IMG.maid },
      { name: '기사 에단', img: IMG.kael }, { name: '언니 셀린', img: IMG.seoha },
    ],
    maps: [
      { point: '시즌 1 끝', author: '로판좋아', saves: 3602, likes: 11488, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '계약 결혼', 'pink'], [2, 0, '심복', null], [3, 1, '정적', 'red'], [4, 0, '질투', 'purple', true]] },
      { point: '시즌 2 · 74화', author: '계약서확인', saves: 1311, likes: 4205, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '부부', 'pink'], [2, 0, '심복', null], [3, 0, '짝사랑', 'pink', true], [4, 0, '화해', 'teal']] },
    ],
  }),
  W({
    slug: 'knight-commander-secret', title: '기사단장의 비밀', kind: '웹툰', img: IMG.kael, color: 'blue',
    tags: ['사제관계', '삼각관계'],
    summary: '무뚝뚝한 기사단장이 숨겨 온 정체가 견습 기사에게 들켜요.',
    people: [
      { name: '단장 아르민', img: IMG.kael }, { name: '기사 이브', img: IMG.fknight }, { name: '견습 토비', img: IMG.commoner },
      { name: '신관 헬무트', img: IMG.muhyun }, { name: '공녀 비비안', img: IMG.lea },
    ],
    maps: [
      { point: '1부 · 48화', author: '기사단팬', saves: 2230, likes: 7756, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '부관', 'blue'], [2, 0, '제자', 'teal'], [3, 0, '비밀 공유', 'purple'], [4, 0, '약혼녀', 'pink']] },
    ],
  }),
  W({
    slug: 'witch-garden', title: '마녀의 정원', kind: '웹툰', img: IMG.seoha, color: 'green',
    tags: ['가족', '라이벌'],
    summary: '숲속 마녀의 정원에 마을 사람들이 하나둘 찾아와요.',
    people: [
      { name: '마녀 릴리스', img: IMG.seoha }, { name: '농부 한스', img: IMG.farmer }, { name: '아이 마리', img: IMG.ffarmer },
      { name: '사냥꾼 볼프', img: IMG.archer }, { name: '신관 루카', img: IMG.muhyun },
    ],
    maps: [
      { point: '봄 편', author: '정원사', saves: 1802, likes: 6044, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '이웃', 'green'], [2, 1, '딸', null], [3, 0, '경계', 'orange'], [4, 0, '마녀 사냥', 'red']] },
      { point: '겨울 편', author: '허브티', saves: 702, likes: 2380, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '은인', 'green'], [2, 0, '제자', 'teal'], [3, 0, '동료', 'blue'], [4, 3, '라이벌', 'orange']] },
    ],
  }),
  W({
    slug: 'knight-elena', title: '여기사 엘레나', kind: '웹툰', img: IMG.fknight, color: 'purple',
    tags: ['라이벌', '사제관계'],
    summary: '왕국 첫 여기사가 기사 서임 시험을 통과하기까지의 이야기예요.',
    people: [
      { name: '엘레나', img: IMG.fknight }, { name: '왕자 루이', img: IMG.kael }, { name: '스승 고드', img: IMG.muhyun },
      { name: '라이벌 카를', img: IMG.doyun }, { name: '시녀 베스', img: IMG.maid },
    ],
    maps: [
      { point: '시험 편 · 33화', author: '갑옷수집가', saves: 1450, likes: 5210, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '후원', 'blue'], [2, 0, '스승', 'teal'], [3, 0, '라이벌', 'orange'], [4, 0, '친구', 'yellow']] },
    ],
  }),
  W({
    slug: 'archer-girl', title: '궁수 소녀', kind: '웹툰', img: IMG.chaerin, color: 'orange',
    tags: ['사제관계', '라이벌', '가족'],
    summary: '시골 마을 궁수 소녀가 대회에 나가며 스승과 라이벌을 만나요.',
    people: [
      { name: '하루', img: IMG.chaerin }, { name: '스승 진', img: IMG.archer }, { name: '라이벌 가온', img: IMG.doyun },
      { name: '촌장', img: IMG.farmer }, { name: '언니 나래', img: IMG.ffarmer },
    ],
    maps: [
      { point: '예선 편', author: '명중', saves: 1990, likes: 6630, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '스승', 'teal'], [2, 0, '라이벌', 'orange'], [3, 0, '할아버지', null], [4, 0, '자매', 'yellow']] },
      { point: '본선 편', author: '과녁', saves: 860, likes: 2911, cast: [0, 1, 2, 3, 4],
        rels: [[1, 0, '스승', 'teal'], [2, 0, '친구', 'blue'], [3, 2, '후원', 'green'], [4, 0, '자매', 'yellow']] },
    ],
  }),
]

export const bySlug = (slug: string) => WORKS.find((w) => w.slug === slug)
export const savesOf = (w: SampleWork) => w.maps.reduce((s, m) => s + m.saves, 0)
export const likesOf = (w: SampleWork) => w.maps.reduce((s, m) => s + m.likes, 0)
const popular = (a: SampleWork, b: SampleWork) => likesOf(b) - likesOf(a)
export const ranked = (list: SampleWork[]) => [...list].sort(popular)

/** 관계도 한 장을 미니 관계도 데이터로 바꾼다. 다섯 명 밖의 인물이 나오는 관계는 뺀다. */
export function miniOf(w: SampleWork, m: SampleMap): Mini {
  const at = (i: number) => (m.cast as number[]).indexOf(i)
  return {
    faces: m.cast.map((i) => w.people[i].img),
    names: m.cast.map((i) => w.people[i].name),
    rels: m.rels.filter(([a, b]) => at(a) >= 0 && at(b) >= 0).map(([a, b, label, c, dash]) => [at(a), at(b), c, dash, label]),
  }
}

/** 모든 관계도 가운데 좋아요가 많은 순 */
export const POPULAR_MAPS = WORKS.flatMap((w) => w.maps.map((m) => ({ work: w, map: m }))).sort((a, b) => b.map.likes - a.map.likes)

/** 검색: 작품 이름, 태그, 인물 이름, 관계 이름 */
export function search(q: string): SampleWork[] {
  const k = q.trim().replace(/^#/, '').toLowerCase()
  if (!k) return []
  const hit = (s: string) => s.toLowerCase().includes(k)
  return ranked(
    WORKS.filter(
      (w) => hit(w.title) || w.tags.some(hit) || w.people.some((p) => hit(p.name)) || w.maps.some((m) => m.rels.some((r) => hit(r[2]))),
    ),
  )
}

export const UPDATES: { slug: string; tag: string; color: Slot; desc: string; when: string }[] = [
  { slug: 'fallen-lady-scribe', tag: '시점 추가', color: 'blue', desc: '2부 끝 시점 추가', when: '2시간 전' },
  { slug: 'knight-commander-secret', tag: '새 관계도', color: 'pink', desc: '인물 5명 관계도 만듦', when: '3시간 전' },
  { slug: 'black-sword-disciple', tag: '관계 수정', color: 'purple', desc: '배신 관계 추가', when: '5시간 전' },
  { slug: 'contract-marriage', tag: '인물 추가', color: 'teal', desc: '언니 셀린 추가', when: '7시간 전' },
]

export const COLLECTIONS: { title: string; desc: string; q: string; img: string; color: Slot }[] = [
  { title: '복잡하게 얽힌 왕실 드라마', desc: '권력, 혈연, 그리고 정략결혼', q: '정략결혼', img: IMG.marsen, color: 'red' },
  { title: '삼각관계 집중 탐구', desc: '누구를 선택할까? 설레는 관계들', q: '삼각관계', img: IMG.lea, color: 'pink' },
  { title: '스승과 제자', desc: '사제 관계가 중심인 무협·판타지', q: '사제관계', img: IMG.muhyun, color: 'teal' },
]

export const KEYWORDS = ['삼각관계', '계약관계', '라이벌', '사제관계', '가족', '정략결혼', '배신']
