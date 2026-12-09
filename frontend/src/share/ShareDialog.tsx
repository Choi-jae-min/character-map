import { useEffect, useState, type FormEvent } from 'react'
import { api } from '../api'
import { errText } from '../account/AuthCard'
import type { User } from '../account/session'
import { navigate } from '../router'
import type { MapDetail, Members, Visibility } from '../types'
import { Modal } from './Modal'

interface Props {
  map: MapDetail
  me: User
  onChanged: (m: MapDetail) => void
  onClose: () => void
}

/**
 * 공유 창 (정책 5장): 공개 범위, 멤버(작성자 포함 3명), 초대, 관계도 지우기.
 * 초대·취소·내보내기·공개 범위·지우기는 작성자만. 공동작업자는 스스로 나가기만.
 */
export function ShareDialog({ map, me, onChanged, onClose }: Props) {
  const owner = map.role === 'owner'
  const [members, setMembers] = useState<Members | null>(null)
  const [email, setEmail] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [note, setNote] = useState<string | null>(null)
  const [ask, setAsk] = useState<Visibility | 'delete' | null>(null)

  const load = () => api.members(map.id).then(setMembers, (e) => setError(errText(e)))
  useEffect(() => {
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [map.id])

  const run = async (f: () => Promise<unknown>, done?: string) => {
    setError(null)
    setNote(null)
    try {
      await f()
      if (done) setNote(done)
      await load()
    } catch (e) {
      setError(errText(e))
    }
  }

  const invite = (e: FormEvent) => {
    e.preventDefault()
    const to = email.trim()
    run(async () => {
      const p = await api.invite(map.id, to)
      setEmail('')
      return p
    }, `${to} 님(회원)에게 초대를 보냈어요. 7일 안에 수락하면 함께 고쳐요.`)
  }
  const setVisibility = (v: Visibility) =>
    run(async () => {
      onChanged(await api.setVisibility(map.id, v))
      setAsk(null)
    })
  const leave = () =>
    run(async () => {
      await api.removeMember(map.id, me.id)
      navigate('/')
    })
  const remove = () =>
    run(async () => {
      await api.deleteMap(map.id)
      navigate('/')
    })

  const seats = members ? members.max - 1 - members.editors.length : 0

  return (
    <Modal title="공유" onClose={onClose}>
      <section className="share-sec" aria-labelledby="vis-title">
        <h3 id="vis-title">공개 범위</h3>
        {map.hidden ? (
          <p className="share-note" role="note">
            신고로 공개가 멈췄어요 · 사유: {map.hidden}. 다시 공개하려면 운영자에게 요청해 주세요.
          </p>
        ) : (
          <div role="radiogroup" aria-label="공개 범위" className="segment">
            {(['private', 'public'] as const).map((v) => (
              <button
                key={v}
                type="button"
                role="radio"
                aria-checked={map.visibility === v}
                disabled={!owner}
                onClick={() => map.visibility !== v && setAsk(v)}
              >
                {v === 'private' ? '비공개' : '전체 공개'}
              </button>
            ))}
          </div>
        )}
        <p className="mute small">
          {map.visibility === 'public' ? '작품 페이지에 올라가 있고, 비회원도 사진까지 읽을 수 있어요.' : '멤버만 볼 수 있어요.'}
          {!owner && ' 공개 범위는 작성자만 바꿔요.'}
        </p>
        {ask === 'public' && (
          <div className="share-confirm" role="alertdialog" aria-label="전체 공개 확인">
            <p>전체 공개하면 사진을 포함해 누구나 볼 수 있어요. 다른 사람에게 보여 줄 권리가 있는 사진만 올려 주세요.</p>
            <button type="button" className="ghost" onClick={() => setAsk(null)}>
              취소
            </button>
            <button type="button" className="primary" onClick={() => setVisibility('public')}>
              전체 공개
            </button>
          </div>
        )}
        {ask === 'private' && (
          <div className="share-confirm" role="alertdialog" aria-label="비공개 확인">
            <p>작품 페이지에서 빠지고, 멤버가 아닌 사람은 더는 볼 수 없어요.</p>
            <button type="button" className="ghost" onClick={() => setAsk(null)}>
              취소
            </button>
            <button type="button" className="primary" onClick={() => setVisibility('private')}>
              비공개로 바꾸기
            </button>
          </div>
        )}
      </section>

      <section className="share-sec" aria-labelledby="mem-title">
        <h3 id="mem-title">
          함께 고치는 사람 {members ? `${members.editors.length + 1}/${members.max}` : ''}
        </h3>
        {members && (
          <ul className="share-list">
            <li>
              <b>{members.owner.username}</b>
              <span className="badge">작성자</span>
            </li>
            {members.editors.map((m) => (
              <li key={m.id}>
                <b>{m.username}</b>
                <span className="badge">공동작업자</span>
                {owner && (
                  <button type="button" className="ghost push" onClick={() => run(() => api.removeMember(map.id, m.id), `${m.username} 님을 제외했어요.`)}>
                    제외
                  </button>
                )}
                {m.id === me.id && (
                  <button type="button" className="ghost push" onClick={leave}>
                    나가기
                  </button>
                )}
              </li>
            ))}
            {members.invites.map((i) => (
              <li key={i.id}>
                <span>{i.username}</span>
                <span className="mute small">초대 대기 · {new Date(i.expiresAt).toLocaleDateString('ko-KR')}까지</span>
                <button type="button" className="ghost push" onClick={() => run(() => api.cancelInvite(i.id), '초대를 취소했어요.')}>
                  취소
                </button>
              </li>
            ))}
          </ul>
        )}
        {owner &&
          (seats > 0 ? (
            <form className="share-invite" onSubmit={invite}>
              <label htmlFor="invite-email">초대할 회원의 이메일</label>
              <div>
                <input id="invite-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="off" />
                <button type="submit" className="primary" disabled={!email.includes('@')}>
                  초대
                </button>
              </div>
              <span className="mute small">이메일 인증을 마친 회원만 초대할 수 있어요. 받은 사람이 수락하면 참여해요.</span>
            </form>
          ) : (
            members && <p className="mute small">정원이 찼어요 (작성자 포함 {members.max}명).</p>
          ))}
      </section>

      {note && <p role="status">{note}</p>}
      {error && (
        <p className="warn" role="alert">
          {error}
        </p>
      )}

      {owner && (
        <section className="share-sec danger" aria-labelledby="del-title">
          <h3 id="del-title">관계도 지우기</h3>
          {ask === 'delete' ? (
            <div className="share-confirm" role="alertdialog" aria-label="지우기 확인">
              <p>모든 시점·인물·사진이 지워지고 되돌릴 수 없어요. 공동작업자도 더는 볼 수 없어요.</p>
              <button type="button" className="ghost" onClick={() => setAsk(null)}>
                취소
              </button>
              <button type="button" className="outline" onClick={remove}>
                지우기
              </button>
            </div>
          ) : (
            <button type="button" className="ghost" onClick={() => setAsk('delete')}>
              이 관계도 지우기…
            </button>
          )}
        </section>
      )}
      <div className="edit-actions">
        <button type="button" className="primary" onClick={onClose}>
          닫기
        </button>
      </div>
    </Modal>
  )
}
