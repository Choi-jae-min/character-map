import { useEffect, useState, type AnchorHTMLAttributes, type MouseEvent } from 'react'

/**
 * 아주 작은 주소 이동. 화면이 둘뿐이라 라이브러리 없이 history API만 쓴다.
 * - /                홈 화면
 * - /maps/{관계도 id} 관계도 편집 화면 (?s={시점 id}로 시점을 고를 수 있음). 예전 작품 id 주소도 같은 번호라 그대로 열린다.
 * - /terms, /privacy 이용약관, 개인정보처리방침 (초안)
 */
export type Route =
  | { page: 'home' }
  | { page: 'map'; mapId: number; snapId: number | null }
  | { page: 'terms' }
  | { page: 'privacy' }

export function parseRoute(pathname: string, search: string): Route {
  const m = pathname.match(/^\/maps\/(\d+)\/?$/)
  if (m) {
    const s = Number(new URLSearchParams(search).get('s'))
    return { page: 'map', mapId: Number(m[1]), snapId: Number.isInteger(s) && s > 0 ? s : null }
  }
  if (pathname === '/terms') return { page: 'terms' }
  if (pathname === '/privacy') return { page: 'privacy' }
  return { page: 'home' }
}

export const mapPath = (mapId: number, snapId?: number | null) => `/maps/${mapId}${snapId ? `?s=${snapId}` : ''}`

const EVENT = 'app:navigate'

export function navigate(to: string, opts: { replace?: boolean } = {}) {
  if (opts.replace) history.replaceState(null, '', to)
  else history.pushState(null, '', to)
  window.dispatchEvent(new Event(EVENT))
  if (!opts.replace) window.scrollTo(0, 0)
}

export function useRoute(): Route {
  const read = () => parseRoute(location.pathname, location.search)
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

/** 앱 안에서 움직이는 링크. 새 탭 열기(Ctrl·⌘ 누르고 클릭)는 브라우저에 맡긴다. */
export function Link({ to, onClick, ...rest }: AnchorHTMLAttributes<HTMLAnchorElement> & { to: string }) {
  const go = (e: MouseEvent<HTMLAnchorElement>) => {
    onClick?.(e)
    if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return
    e.preventDefault()
    navigate(to)
  }
  return <a href={to} onClick={go} {...rest} />
}
