import { Modal } from '../share/Modal'
import { ARROW } from '../parse'

/** 409 응답: 서버의 지금 값(theirs), 고친 사람(by). mine은 화면이 보낸 연산 (보낸 칸만). */
export interface Conflict {
  by: string
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  mine: any
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  theirs: any
}

/** 한 줄을 사람이 읽을 글로 (관계, 인물, 소속, 시점 모두) */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
function describe(x: any, deleting = false): string {
  if (deleting) return '지우기'
  if (x.label !== undefined && x.a !== undefined) {
    const tag = x.status === 'secret' ? ' (비밀)' : x.status === 'ended' ? ' (끝남)' : ''
    return `${x.starred ? '[주요] ' : ''}${x.a} ${ARROW[x.kind as keyof typeof ARROW] ?? '→'} ${x.b} : ${x.label}${tag}`
  }
  const parts = [x.name, x.description, x.badges, x.label, x.episode != null ? `${x.episode}화` : null].filter(Boolean)
  return parts.length ? parts.join(' · ') : '(바뀐 내용)'
}

/**
 * "○○님이 방금 이 줄을 고쳤어요" (정책 5장).
 * 화면은 이미 그쪽 값(theirs)으로 바뀌어 있다. 내 것으로 다시 덮을지 고른다.
 */
export function ConflictDialog(p: { conflict: Conflict; onMine: () => void; onTheirs: () => void }) {
  const { by, mine, theirs } = p.conflict
  const deleting = String(mine.type).endsWith('.delete')
  return (
    <Modal title={`${by}님이 방금 이 줄을 고쳤어요`} onClose={p.onTheirs}>
      <dl className="conflict">
        <dt>{by}님이 고친 것 (지금 저장된 값)</dt>
        <dd>{describe(theirs)}</dd>
        <dt>내가 보내려던 것</dt>
        <dd>{describe({ ...theirs, ...mine }, deleting)}</dd>
      </dl>
      <div className="edit-actions">
        <button type="button" className="ghost" onClick={p.onTheirs}>
          그대로 두기
        </button>
        <button type="button" className="primary" onClick={p.onMine}>
          {deleting ? '그래도 지우기' : '내 것으로 바꾸기'}
        </button>
      </div>
    </Modal>
  )
}
