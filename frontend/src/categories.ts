import type { CategoryId } from './types'

export interface Category {
  id: CategoryId
  name: string
  color: string
  keywords: string[]
}

// 위에서부터 차례로 검사한다. "배신한 동료"는 '적'이 먼저라서 적으로 분류된다.
export const CATEGORIES: Category[] = [
  { id: 'foe', name: '적', color: '#e5484d', keywords: ['적', '원수', '라이벌', '숙적', '경쟁', '배신', '복수', '대립', '증오', '살해'] },
  { id: 'love', name: '연인', color: '#e93d82', keywords: ['연인', '애인', '약혼', '부부', '남편', '아내', '짝사랑', '썸', '첫사랑', '호감', '사랑', '정혼'] },
  { id: 'fam', name: '가족', color: '#f59e0b', keywords: ['가족', '부모', '아버지', '어머니', '아빠', '엄마', '형', '오빠', '누나', '언니', '동생', '남매', '형제', '자매', '아들', '딸', '조부', '할아버지', '할머니', '삼촌', '이모', '고모', '사촌', '의붓', '양녀', '양자'] },
  { id: 'ally', name: '동료', color: '#3b82f6', keywords: ['동료', '친구', '동맹', '스승', '제자', '사부', '부하', '주군', '상사', '파티', '길드', '계약', '호위', '기사', '소꿉', '동기', '협력', '충신'] },
  { id: 'etc', name: '기타', color: '#8b8d98', keywords: [] },
]

export const CATEGORY_BY_ID = Object.fromEntries(CATEGORIES.map((c) => [c.id, c])) as Record<CategoryId, Category>
export const CATEGORY_BY_NAME = Object.fromEntries(CATEGORIES.map((c) => [c.name, c])) as Record<string, Category>
