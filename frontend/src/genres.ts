import type { WorkSummary } from './types'

/** 장르 입력칸 자동완성에 먼저 보여 줄 장르. 자유롭게 적을 수도 있다. */
export const SUGGESTED_GENRES = ['판타지', '로맨스판타지', '로맨스', '무협', '현대판타지']
/** 장르가 없는 작품을 묶는 이름 */
export const ETC = '기타'

/** 작품들에 쓰인 장르 + 추천 장르 (자동완성용, 겹치지 않게) */
export function genreOptions(works: Pick<WorkSummary, 'genre'>[]) {
  return [...new Set([...SUGGESTED_GENRES, ...works.map((w) => w.genre).filter((g): g is string => !!g)])]
}
