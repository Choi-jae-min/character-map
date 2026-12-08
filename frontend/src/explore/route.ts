import { useEffect, useState, type MouseEvent } from 'react'
import { api } from '../api'
import type { Kind } from './sample'

// 둘러보기 화면 안에서만 쓰는 작은 주소 처리. 페이지를 새로 불러오지 않고 화면만 바꾼다.
// /works            메인
// /works?kind=novel 소설만 (webtoon, all)
// /works?q=삼각관계  검색
// /works/작품주소    작품 상세 (?map=관계도 id 이면 미리보기를 연다)
export type Route =
  | { view: 'home' }
  | { view: 'list'; kind: Kind | null; q: string }
  | { view: 'work'; slug: string; map: string | null }

export const KIND_PARAM: Record<Kind, string> = { 소설: 'novel', 웹툰: 'webtoon' }
const PARAM_KIND: Record<string, Kind> = { novel: '소설', webtoon: '웹툰' }

function read(): Route {
  const path = window.location.pathname.replace(/\/+$/, '')
  const sp = new URLSearchParams(window.location.search)
  const slug = path.match(/^\/works\/([^/]+)$/)?.[1]
  if (slug) return { view: 'work', slug: decodeURIComponent(slug), map: sp.get('map') }
  const kind = sp.get('kind')
  const q = sp.get('q') ?? ''
  if (kind || q) return { view: 'list', kind: PARAM_KIND[kind ?? ''] ?? null, q }
  return { view: 'home' }
}

const EVENT = 'castmap:route'

export function go(href: string, replace = false) {
  const before = window.location.pathname
  if (replace) history.replaceState(null, '', href)
  else history.pushState(null, '', href)
  window.dispatchEvent(new Event(EVENT))
  // 같은 작품에서 관계도 미리보기만 여는 경우에는 스크롤을 그대로 둔다
  const samePage = window.location.pathname === before && href.includes('map=')
  if (!replace && !samePage) window.scrollTo(0, 0)
}

export function useRoute(): Route {
  const [route, setRoute] = useState(read)
  useEffect(() => {
    const on = () => setRoute(read())
    window.addEventListener('popstate', on)
    window.addEventListener(EVENT, on)
    return () => {
      window.removeEventListener('popstate', on)
      window.removeEventListener(EVENT, on)
    }
  }, [])
  return route
}

/** /works 안의 링크는 화면만 바꾸고, 새 탭으로 열기(Ctrl·Cmd 클릭)는 그대로 둔다. */
export function onNav(e: MouseEvent<HTMLAnchorElement>) {
  if (e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return
  e.preventDefault()
  go(e.currentTarget.getAttribute('href')!)
}

export const listHref = (kind: Kind | null, q = '') => {
  const sp = new URLSearchParams()
  if (q) sp.set('q', q)
  sp.set('kind', kind ? KIND_PARAM[kind] : 'all')
  if (q && !kind) sp.delete('kind')
  return `/works?${sp}`
}
export const workHref = (slug: string, map?: string) => `/works/${slug}${map ? `?map=${map}` : ''}`

/** 이 이름의 내 작품이 있으면 열고, 없으면 새로 만들어서 관계도 화면으로 간다. */
export async function startMap(title: string) {
  const name = title.trim()
  if (!name) {
    window.location.href = '/map'
    return
  }
  const mine = await api.works()
  const found = mine.find((w) => w.title === name)
  const id = found ? found.id : (await api.createWork(name)).id
  window.location.href = `/map?work=${id}`
}
