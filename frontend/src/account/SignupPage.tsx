import { useState, type FormEvent } from 'react'
import { ApiError, call } from '../api'
import { Link } from '../router'
import { AuthCard, Field, errText } from './AuthCard'
import { useSession } from './session'

const NAME = /^[a-z0-9_]{4,20}$/

/** 가입 (정책 13장). 가입하면 인증 메일을 보내고, 인증을 마쳐야 로그인할 수 있다. */
export function SignupPage() {
  const { termsVersion } = useSession()
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [age, setAge] = useState(false)
  const [terms, setTerms] = useState(false)
  const [error, setError] = useState<{ field: string; text: string } | null>(null)
  const [sentTo, setSentTo] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const nameError = username && !NAME.test(username) ? '영어 소문자, 숫자, _ 로 4~20자예요.' : null
  const pwError =
    password && (password.length < 8 || password.length > 64)
      ? '8~64자로 정해 주세요.'
      : password && password.toLowerCase() === username.toLowerCase()
        ? '아이디와 다르게 정해 주세요.'
        : null
  const ok = NAME.test(username) && email.includes('@') && password.length >= 8 && !pwError && age && terms

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!ok) return
    setBusy(true)
    setError(null)
    try {
      await call('POST', '/api/auth/signup', {
        username,
        email: email.trim(),
        password,
        ageConfirmed: age,
        termsAgreed: terms,
        termsVersion,
      })
      setSentTo(email.trim())
    } catch (err) {
      const code = err instanceof ApiError ? err.code : null
      setError({ field: code === 'USERNAME_TAKEN' ? 'username' : code === 'EMAIL_TAKEN' ? 'email' : 'form', text: errText(err) })
      setBusy(false)
    }
  }

  if (sentTo)
    return (
      <AuthCard title="메일을 확인해 주세요">
        <p>
          <b>{sentTo}</b>로 인증 메일을 보냈어요. 메일의 링크를 24시간 안에 눌러 주세요. 인증을 마치면 로그인할 수 있어요.
        </p>
        <div className="auth-links">
          <Link to="/verify">메일이 오지 않았나요? 다시 받기</Link>
          <Link to="/login">로그인</Link>
        </div>
      </AuthCard>
    )

  return (
    <AuthCard title="가입하기">
      <form onSubmit={submit} noValidate>
        <Field
          label="아이디"
          value={username}
          onChange={(v) => setUsername(v.toLowerCase())}
          autoComplete="username"
          hint="영어 소문자, 숫자, _ 로 4~20자. 다른 사람에게 보여요."
          error={nameError ?? (error?.field === 'username' ? error.text : null)}
          autoFocus
        />
        <Field
          label="이메일"
          type="email"
          value={email}
          onChange={setEmail}
          autoComplete="email"
          hint="인증·비밀번호 찾기·초대에만 써요. 다른 사람에게 보이지 않아요."
          error={error?.field === 'email' ? error.text : null}
        />
        <Field label="비밀번호" type="password" value={password} onChange={setPassword} autoComplete="new-password" hint="8~64자" error={pwError} />
        <label className="auth-check">
          <input type="checkbox" checked={age} onChange={(e) => setAge(e.target.checked)} />
          <span>만 14세 이상이에요</span>
        </label>
        <label className="auth-check">
          <input type="checkbox" checked={terms} onChange={(e) => setTerms(e.target.checked)} />
          <span>
            <a href="/terms" target="_blank" rel="noopener">
              이용약관
            </a>
            과{' '}
            <a href="/privacy" target="_blank" rel="noopener">
              개인정보처리방침
            </a>
            에 동의해요 (초안)
          </span>
        </label>
        {error?.field === 'form' && (
          <p className="field-error" role="alert">
            {error.text}
          </p>
        )}
        <button type="submit" className="primary" disabled={busy || !ok}>
          {busy ? '가입 중…' : '가입하기'}
        </button>
      </form>
      <div className="auth-links">
        <Link to="/login">이미 가입했어요</Link>
      </div>
    </AuthCard>
  )
}
