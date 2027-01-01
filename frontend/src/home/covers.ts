// 작품 기본 표지: 실제 표지는 저작권 때문에 쓰지 않고, 작품 번호로 바탕색과 실루엣을 정한다.
// 같은 작품은 언제나 같은 표지가 나온다. 그림은 frontend/scripts/cover_images.py로 만든다.
const COLORS = ['#2f4590', '#d9607e', '#3f9c8a', '#d9a520', '#8a2f22', '#7f9fd6', '#e2762f', '#6d2b63', '#5aa84f', '#c9b27a']
const FIGURES = 14

export function coverOf(workId: number) {
  const n = Math.abs(workId)
  // 이웃한 번호끼리 색도 그림도 겹치지 않게 서로 다른 걸음으로 돈다
  const figure = ((n * 5) % FIGURES) + 1
  return { color: COLORS[n % COLORS.length], src: `/covers/s${String(figure).padStart(2, '0')}-v1.webp` }
}
