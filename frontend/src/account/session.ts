import { useSyncExternalStore } from 'react'
import { call } from '../api'

/** 로그인한 사람. 비회원이면 null. */
export interface User {
  id: number
  username: string
  admin: boolean
}

interface Me {
  user: User | null
  termsVersion: string
}

type State = { ready: boolean; user: User | null; termsVersion: string }

let state: State = { ready: false, user: null, termsVersion: '' }
const subs = new Set<() => void>()
let loading: Promise<void> | null = null

function set(next: State) {
  state = next
  subs.forEach((f) => f())
}

/** 서버에 지금 로그인한 사람을 묻는다. XSRF-TOKEN 쿠키도 이때 받는다. */
export function refresh(): Promise<void> {
  loading = call<Me>('GET', '/api/auth/me').then(
    (me) => set({ ready: true, user: me.user, termsVersion: me.termsVersion }),
    () => set({ ...state, ready: true }),
  )
  return loading
}

export function setUser(user: User | null) {
  set({ ...state, ready: true, user })
}

export async function logout() {
  await call<void>('POST', '/api/auth/logout')
  await refresh()
}

/** 화면에서 쓰는 로그인 상태. 처음 부르면 서버에 한 번 묻는다. */
export function useSession(): State {
  if (!loading) void refresh()
  return useSyncExternalStore(
    (f) => {
      subs.add(f)
      return () => subs.delete(f)
    },
    () => state,
  )
}

/** 로그인 화면 주소. 로그인 뒤 돌아올 곳(next)을 붙인다. */
export const loginPath = (next = location.pathname + location.search) => `/login?next=${encodeURIComponent(next)}`

/** next는 우리 사이트 안 주소만 받는다 (다른 사이트로 보내기 막기). */
export function safeNext(raw: string | null): string {
  return raw && raw.startsWith('/') && !raw.startsWith('//') ? raw : '/'
}
