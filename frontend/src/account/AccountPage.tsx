import { useEffect, useState, type FormEvent } from 'react'
import { call } from '../api'
import { Link, navigate } from '../router'
import { AuthCard, Field, errText, FieldError } from './AuthCard'
import { loginPath, refresh, useSession } from './session'

interface Info {
  username: string
  email: string
  admin: boolean
  ownedMaps: number
  shared: { mapId: number; title: string; members: string[] }[]
}

/** 계정 설정·탈퇴 (/account, 정책 14장). */
export function AccountPage() {
  const { ready, user } = useSession()
  const [info, setInfo] = useState<Info | null>(null)
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!ready) return
    if (!user) return navigate(loginPath(), { replace: true })
    call<Info>('GET', '/api/account').then(setInfo, (e) => setError(errText(e)))
  }, [ready, user])

  const withdraw = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await call('DELETE', '/api/account', { password })
      await refresh()
      navigate('/', { replace: true })
    } catch (err) {
      setError(errText(err))
      setBusy(false)
    }
  }

  if (!info) return <AuthCard title="내 계정">{error ? <FieldError>{error}</FieldError> : <p role="status">불러오는 중…</p>}</AuthCard>
  return (
    <AuthCard title="내 계정" wide>
      <dl className="auth-note">
        <dt className="mute small">아이디</dt>
        <dd>{info.username}</dd>
        <dt className="mute small">이메일</dt>
        <dd>{info.email}</dd>
      </dl>
      <div className="auth-links">
        <Link to="/forgot">비밀번호 바꾸기 (메일로 링크 받기)</Link>
      </div>
      <section className="auth-danger" aria-labelledby="leave-title">
        <h3 id="leave-title">탈퇴</h3>
        {info.admin ? (
          <p>운영자 계정은 탈퇴할 수 없어요.</p>
        ) : (
          <>
            <p>
              탈퇴하면 계정과 내가 만든 관계도 <b>{info.ownedMaps}개</b>(시점·인물·사진 포함)가 바로 지워지고 되돌릴 수 없어요. 다른 사람
              관계도에 참여한 것은 풀려요.
            </p>
            {info.shared.length > 0 && (
              <div>
                <p>공동작업자가 있는 관계도도 함께 지워져요:</p>
                <ul>
                  {info.shared.map((s) => (
                    <li key={s.mapId}>
                      {s.title} — {s.members.join(', ')}
                    </li>
                  ))}
                </ul>
              </div>
            )}
            <p className="auth-note">지우기 전에 남기고 싶은 관계도는 "이미지로 저장"으로 받아 두세요.</p>
            <form onSubmit={withdraw} noValidate>
              <Field label="비밀번호 확인" type="password" value={password} onChange={setPassword} autoComplete="current-password" error={error} />
              <button type="submit" className="outline" disabled={busy || !password}>
                {busy ? '지우는 중…' : '탈퇴하고 모두 지우기'}
              </button>
            </form>
          </>
        )}
      </section>
    </AuthCard>
  )
}
