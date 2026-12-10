import { useState, type FormEvent } from 'react'
import { call } from '../api'
import { navigate } from '../router'
import { AuthCard, Field, errText } from './AuthCard'
import { setUser, type User } from './session'

/**
 * 운영자 전용 로그인 (/admin/login, 2026-12-10 결정). 서버가 계정 역할(ADMIN)을 확인한다.
 * 회원 로그인(/login)으로는 운영자 계정이 들어올 수 없고, 이 화면으로는 회원 계정이 들어올 수 없다.
 * 가입·비밀번호 찾기 링크는 두지 않는다 (운영자 비밀번호는 서버 비밀 저장소에서만 바뀜).
 */
export function AdminLoginPage() {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      const u = await call<User>('POST', '/api/auth/admin/login', { username: username.trim(), password })
      setUser(u)
      navigate('/', { replace: true })
    } catch (err) {
      setError(errText(err))
      setBusy(false)
    }
  }

  return (
    <AuthCard title="운영자 로그인">
      <form onSubmit={submit} noValidate>
        <Field label="운영자 아이디" value={username} onChange={setUsername} autoComplete="username" autoFocus />
        <Field label="비밀번호" type="password" value={password} onChange={setPassword} autoComplete="current-password" />
        {error && (
          <p className="field-error" role="alert">
            {error}
          </p>
        )}
        <button type="submit" className="primary" disabled={busy || !username.trim() || !password}>
          {busy ? '로그인 중…' : '운영자로 로그인'}
        </button>
      </form>
    </AuthCard>
  )
}
