import { useState, type FormEvent } from 'react'
import { call } from '../api'
import { Link } from '../router'
import { AuthCard, Field, errText } from './AuthCard'

/** 아이디·비밀번호 찾기 (정책 15장). 메일에 아이디와 재설정 링크(30분)가 들어간다. */
export function ForgotPage() {
  const [email, setEmail] = useState('')
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    try {
      await call('POST', '/api/auth/forgot', { email: email.trim() })
      setDone(true)
    } catch (err) {
      setError(errText(err))
    }
  }
  return (
    <AuthCard title="아이디·비밀번호 찾기">
      {done ? (
        <p role="status">가입한 주소라면 아이디와 비밀번호 재설정 링크를 보냈어요. 링크는 30분 동안, 한 번만 쓸 수 있어요.</p>
      ) : (
        <form onSubmit={submit} noValidate>
          <Field label="가입한 이메일" type="email" value={email} onChange={setEmail} autoComplete="email" error={error} autoFocus />
          <button type="submit" className="primary" disabled={!email.includes('@')}>
            메일 받기
          </button>
        </form>
      )}
      <div className="auth-links">
        <Link to="/login">로그인</Link>
      </div>
    </AuthCard>
  )
}
