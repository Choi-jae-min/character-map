import { useEffect, useState } from 'react'
import { call } from '../api'
import { Link, mapPath, navigate } from '../router'
import { AuthCard, errText } from './AuthCard'
import { loginPath, useSession } from './session'

export interface InviteCard {
  id: number
  mapId: number
  title: string
  owner: string
  status: 'pending' | 'accepted' | 'declined' | 'canceled'
  expiresAt: string
}

export const acceptInvite = (id: number) => call<InviteCard>('POST', `/api/invites/${id}/accept`)
export const declineInvite = (id: number) => call<void>('POST', `/api/invites/${id}/decline`)

/** 초대 수락 (/invites/{id}, 정책 5장). 로그인하지 않았으면 로그인 뒤 돌아온다. */
export function InvitePage({ id }: { id: number }) {
  const { ready, user } = useSession()
  const [invite, setInvite] = useState<InviteCard | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [declined, setDeclined] = useState(false)

  useEffect(() => {
    if (!ready) return
    if (!user) return navigate(loginPath(), { replace: true })
    call<InviteCard>('GET', `/api/invites/${id}`).then(setInvite, (e) => setError(errText(e)))
  }, [ready, user, id])

  const accept = async () => {
    try {
      const r = await acceptInvite(id)
      navigate(mapPath(r.mapId), { replace: true })
    } catch (e) {
      setError(errText(e))
    }
  }
  const decline = async () => {
    try {
      await declineInvite(id)
      setDeclined(true)
    } catch (e) {
      setError(errText(e))
    }
  }

  return (
    <AuthCard title="공동 편집 초대">
      {!invite && !error && <p role="status">불러오는 중…</p>}
      {invite && !declined && (
        <>
          <p>
            <b>{invite.owner}</b>님이 <b>"{invite.title}"</b> 관계도를 함께 고치자고 초대했어요.
          </p>
          {invite.status === 'pending' ? (
            <>
              <p className="mute small">{new Date(invite.expiresAt).toLocaleDateString('ko-KR')}까지 답할 수 있어요. 작성자 포함 3명까지 함께 고쳐요.</p>
              <button type="button" className="primary" onClick={accept}>
                수락하고 열기
              </button>
              <button type="button" className="outline" onClick={decline}>
                거절
              </button>
            </>
          ) : invite.status === 'accepted' ? (
            <Link to={mapPath(invite.mapId)} className="primary">
              관계도 열기
            </Link>
          ) : (
            <p>이미 끝난 초대예요.</p>
          )}
        </>
      )}
      {declined && <p role="status">초대를 거절했어요.</p>}
      {error && (
        <p className="field-error" role="alert">
          {error}
        </p>
      )}
      <div className="auth-links">
        <Link to="/">홈으로</Link>
      </div>
    </AuthCard>
  )
}
