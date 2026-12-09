import { useState, type FormEvent } from 'react'
import { call } from '../api'
import { Link } from '../router'
import { AuthCard, Field, errText } from './AuthCard'
import { refresh } from './session'

/** 새 비밀번호 (/reset?token=). 바꾸면 이 계정의 모든 기기에서 로그아웃된다. */
export function ResetPage() {
  const token = new URLSearchParams(location.search).get('token') ?? ''
  const [password, setPassword] = useState('')
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    try {
      await call('POST', '/api/auth/reset', { token, password })
      await refresh()
      setDone(true)
    } catch (err) {
      setError(errText(err))
    }
  }
  return (
    <AuthCard title="새 비밀번호">
      {done ? (
        <>
          <p role="status">비밀번호를 바꿨어요. 모든 기기에서 로그아웃됐으니 새 비밀번호로 로그인해 주세요.</p>
          <Link to="/login" className="primary">
            로그인하기
          </Link>
        </>
      ) : (
        <form onSubmit={submit} noValidate>
          <Field label="새 비밀번호" type="password" value={password} onChange={setPassword} autoComplete="new-password" hint="8~64자, 아이디와 다르게" error={error} autoFocus />
          <button type="submit" className="primary" disabled={password.length < 8 || !token}>
            바꾸기
          </button>
        </form>
      )}
      {!done && !token && (
        <p className="field-error" role="alert">
          링크가 올바르지 않아요. <Link to="/forgot">다시 요청</Link>해 주세요.
        </p>
      )}
    </AuthCard>
  )
}
