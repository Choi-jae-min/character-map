import { useState } from 'react'
import { call } from '../api'
import { errText } from '../account/AuthCard'
import { navigate } from '../router'
import type { Card } from '../types'

type Category = 'photo' | 'name' | 'copyright'
const LABEL: Record<Category, string> = { photo: '부적절한 사진', name: '부적절한 이름', copyright: '저작권' }

/**
 * 운영자 강제 삭제 (정책 16장, 2026-12-10 결정). 운영자는 내용을 고치지 않고 지우기만 한다.
 * 사유 분류(사진·이름·저작권)와 사유 글이 있어야 하고, 서버가 누가·무엇을·왜·언제를 기록한다.
 * 사진 지우기는 고른 인물의 사진을 이 관계도의 모든 시점에서 지운다. 관계도 지우기는 되돌릴 수 없다.
 */
export function AdminPanel({ mapId, card }: { mapId: number; card: Card | null }) {
  const [category, setCategory] = useState<Category>('copyright')
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState<string | null>(null)
  const body = { category, reason: reason.trim() }
  const ready = !busy && reason.trim().length > 0

  const run = async (what: string, fn: () => Promise<void>) => {
    if (!window.confirm(`${what}\n\n분류: ${LABEL[category]}\n사유: ${reason.trim()}\n\n되돌릴 수 없어요. 계속할까요?`)) return
    setBusy(true)
    setMsg(null)
    try {
      await fn()
    } catch (e) {
      setMsg(errText(e))
    } finally {
      setBusy(false)
    }
  }

  const removeMap = () =>
    run('이 관계도를 통째로 지워요.', async () => {
      await call<void>('DELETE', `/api/admin/maps/${mapId}`, body)
      navigate('/', { replace: true })
    })
  const removePhoto = (c: Card) =>
    run(`지금 보고 있는 시점의 "${c.name}" 카드 사진 한 장만 지워요. 다른 시점의 사진은 그대로예요.`, async () => {
      const r = await call<{ removed: number; cardIds: number[] }>('DELETE', `/api/admin/cards/${c.id}/photo`, body)
      setMsg(`카드 ${r.cardIds.join(', ')}의 사진을 지웠어요. 새로고침하면 반영돼요.`)
    })

  return (
    <section className="admin-panel" aria-labelledby="admin-title">
      <h2 id="admin-title">운영자 삭제</h2>
      <label>
        <span className="mute small">사유 분류</span>
        <select value={category} onChange={(e) => setCategory(e.target.value as Category)}>
          {(Object.keys(LABEL) as Category[]).map((k) => (
            <option key={k} value={k}>
              {LABEL[k]}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span className="mute small">사유 (꼭 적어요, 500자까지)</span>
        <textarea value={reason} maxLength={500} rows={3} onChange={(e) => setReason(e.target.value)} />
      </label>
      {card && card.photoVersion != null && category !== 'name' && (
        <button type="button" className="ghost" onClick={() => removePhoto(card)} disabled={!ready}>
          이 시점의 "{card.name}" 사진 지우기
        </button>
      )}
      <button type="button" className="ghost danger" onClick={removeMap} disabled={!ready}>
        관계도 지우기
      </button>
      {msg && <p role="status">{msg}</p>}
    </section>
  )
}
