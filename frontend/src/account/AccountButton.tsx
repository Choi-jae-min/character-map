import { useEffect, useRef, useState } from 'react'
import { Link, navigate } from '../router'
import { loginPath, logout, useSession } from './session'

/** 머리줄 계정 버튼: 비회원이면 "로그인", 회원이면 아이디 첫 글자 → 메뉴(내 계정, 로그아웃). */
export function AccountButton() {
  const { ready, user } = useSession()
  const [open, setOpen] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const close = (e: MouseEvent) => !box.current?.contains(e.target as Node) && setOpen(false)
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', close)
    document.addEventListener('keydown', esc)
    return () => {
      document.removeEventListener('mousedown', close)
      document.removeEventListener('keydown', esc)
    }
  }, [open])

  if (!ready) return <span className="square account" aria-hidden="true" />
  if (!user)
    return (
      <Link to={loginPath()} className="account-login">
        로그인
      </Link>
    )
  return (
    <div className="snap" ref={box}>
      <button
        type="button"
        className="square account"
        aria-expanded={open}
        aria-haspopup="true"
        aria-label={`내 계정 (${user.username})`}
        title={user.username}
        onClick={() => setOpen(!open)}
      >
        {user.username.slice(0, 1).toUpperCase()}
      </button>
      {open && (
        <div className="snap-menu account-menu">
          <span className="mute small">
            {user.username}
            {user.admin && ' · 운영자'}
          </span>
          <ul>
            <li>
              <button type="button" onClick={() => (setOpen(false), navigate('/account'))}>
                내 계정
              </button>
            </li>
            <li>
              <button type="button" onClick={async () => (setOpen(false), await logout(), navigate('/'))}>
                로그아웃
              </button>
            </li>
          </ul>
        </div>
      )}
    </div>
  )
}
