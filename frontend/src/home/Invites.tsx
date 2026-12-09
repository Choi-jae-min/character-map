import { useState } from 'react'
import { acceptInvite, declineInvite } from '../account/InvitePage'
import { errText } from '../account/AuthCard'
import { mapPath, navigate } from '../router'
import type { ReceivedInvite } from '../types'

/** 받은 초대 (정책 11장): 대기 중인 초대가 있으면 홈 맨 위에 보이고 수락·거절한다. */
export function Invites({ items, onChange }: { items: ReceivedInvite[]; onChange: () => void }) {
  const [error, setError] = useState<string | null>(null)
  if (items.length === 0) return null
  const accept = async (i: ReceivedInvite) => {
    try {
      await acceptInvite(i.id)
      navigate(mapPath(i.mapId))
    } catch (e) {
      setError(errText(e))
      onChange()
    }
  }
  const decline = async (i: ReceivedInvite) => {
    try {
      await declineInvite(i.id)
    } catch (e) {
      setError(errText(e))
    }
    onChange()
  }
  return (
    <section aria-labelledby="inv-title" className="home-sec invites">
      <div className="sec-title">
        <h2 id="inv-title">받은 초대</h2>
        <p>수락하면 함께 고칠 수 있어요</p>
      </div>
      <ul className="work-rows">
        {items.map((i) => (
          <li key={i.id} className="invite-row">
            <span>
              <b>{i.owner}</b>님의 <b className="map-title">"{i.title}"</b>
            </span>
            <span className="mute small push">{new Date(i.expiresAt).toLocaleDateString('ko-KR')}까지</span>
            <button type="button" className="primary" onClick={() => accept(i)}>
              수락
            </button>
            <button type="button" className="ghost" onClick={() => decline(i)}>
              거절
            </button>
          </li>
        ))}
      </ul>
      {error && (
        <p className="warn" role="alert">
          {error}
        </p>
      )}
    </section>
  )
}
