import { useEffect, useState, type FormEvent } from 'react'
import { call } from '../api'
import { Link } from '../router'
import { AuthCard, Field, errText } from './AuthCard'

// 토큰은 한 번만 쓸 수 있어서, 개발 모드에서 효과가 두 번 돌아도 한 번만 보낸다
const sent = new Map<string, Promise<unknown>>()

/** 이메일 인증 (/verify?token=). 토큰이 없으면 인증 메일 다시 받기. */
export function VerifyPage() {
  const token = new URLSearchParams(location.search).get('token')
  const [state, setState] = useState<'wait' | 'done' | 'fail'>('wait')
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!token) return
    if (!sent.has(token)) sent.set(token, call('POST', '/api/auth/verify', { token }))
    sent.get(token)!.then(
      () => setState('done'),
      (e) => (setState('fail'), setError(errText(e))),
    )
  }, [token])

  if (!token) return <Resend />
  return (
    <AuthCard title="이메일 인증">
      {state === 'wait' && <p role="status">확인하는 중이에요…</p>}
      {state === 'done' && (
        <>
          <p role="status">인증을 마쳤어요. 이제 로그인할 수 있어요.</p>
          <Link to="/login" className="primary">
            로그인하기
          </Link>
        </>
      )}
      {state === 'fail' && (
        <>
          <p className="field-error" role="alert">
            {error}
          </p>
          <Resend inline />
        </>
      )}
    </AuthCard>
  )
}

/** 인증 메일 다시 받기. 가입 여부와 상관없이 같은 안내를 보여 준다. */
function Resend({ inline }: { inline?: boolean }) {
  const [email, setEmail] = useState('')
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const submit = async (e: FormEvent) => {
    e.preventDefault()
    try {
      await call('POST', '/api/auth/resend', { email: email.trim() })
      setDone(true)
    } catch (err) {
      setError(errText(err))
    }
  }
  const body = done ? (
    <p role="status">가입한 주소라면 인증 메일을 보냈어요. 메일함을 확인해 주세요.</p>
  ) : (
    <form onSubmit={submit} noValidate>
      <Field label="가입한 이메일" type="email" value={email} onChange={setEmail} autoComplete="email" error={error} />
      <button type="submit" className="primary" disabled={!email.includes('@')}>
        인증 메일 다시 받기
      </button>
    </form>
  )
  return inline ? body : <AuthCard title="인증 메일 다시 받기">{body}</AuthCard>
}
