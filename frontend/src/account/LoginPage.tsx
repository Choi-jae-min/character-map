import { useState, type FormEvent } from 'react'
import { ApiError, call } from '../api'
import { Link, navigate } from '../router'
import { AuthCard, Field, errText } from './AuthCard'
import { safeNext, setUser, type User } from './session'

/** 로그인 (/login?next=). 이메일 인증 전이면 인증 메일 다시 보내기를 안내한다. */
export function LoginPage() {
  const next = safeNext(new URLSearchParams(location.search).get('next'))
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [unverified, setUnverified] = useState(false)
  const [busy, setBusy] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    setUnverified(false)
    try {
      const u = await call<User>('POST', '/api/auth/login', { username: username.trim(), password })
      setUser(u)
      navigate(next, { replace: true })
    } catch (err) {
      setUnverified(err instanceof ApiError && err.code === 'EMAIL_UNVERIFIED')
      setError(errText(err))
      setBusy(false)
    }
  }

  return (
    <AuthCard title="로그인">
      <form onSubmit={submit} noValidate>
        <Field label="아이디" value={username} onChange={setUsername} autoComplete="username" autoFocus />
        <Field label="비밀번호" type="password" value={password} onChange={setPassword} autoComplete="current-password" />
        {error && (
          <p className="field-error" role="alert">
            {error}
          </p>
        )}
        {unverified && (
          <p className="auth-note">
            가입할 때 받은 메일의 링크를 눌러 인증을 마쳐 주세요. 메일이 없으면 <Link to="/verify">인증 메일 다시 받기</Link>.
          </p>
        )}
        <button type="submit" className="primary" disabled={busy || !username.trim() || !password}>
          {busy ? '로그인 중…' : '로그인'}
        </button>
      </form>
      <div className="auth-links">
        <Link to={`/signup?next=${encodeURIComponent(next)}`}>가입하기</Link>
        <Link to="/forgot">아이디·비밀번호 찾기</Link>
      </div>
    </AuthCard>
  )
}
