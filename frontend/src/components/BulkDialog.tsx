import { useEffect, useRef, useState } from 'react'
import { parseText } from '../parse'

interface Props {
  initial: string
  onApply: (text: string) => void
  onClose: () => void
}

/** "글로 한꺼번에 입력": 여러 줄을 한 번에 붙여넣고 관계 목록을 통째로 바꾼다. */
export function BulkDialog({ initial, onApply, onClose }: Props) {
  const ref = useRef<HTMLDialogElement>(null)
  const [text, setText] = useState(initial)
  useEffect(() => {
    ref.current?.showModal()
  }, [])
  const parsed = parseText(text)
  return (
    <dialog ref={ref} className="bulk" onClose={onClose} aria-labelledby="bulk-title">
      <h2 id="bulk-title">글로 한꺼번에 입력</h2>
      <p className="help">
        한 줄에 하나씩 <b>인물 → 인물 : 관계</b>로 적어요. 서로 같은 관계면 <b>↔</b>, 방향이 없으면 <b>-</b>. 숨긴 관계는 끝에{' '}
        <b>[비밀]</b>, 끝난 관계는 <b>[끝남]</b>. 인물 이름만 적으면 관계 없는 인물로 들어가요. 고른 색과 별표는 같은 줄이면 그대로 남아요.
      </p>
      <textarea value={text} onChange={(e) => setText(e.target.value)} spellCheck={false} aria-label="관계 글" />
      {parsed.badLines.length > 0 && <p className="warn">{parsed.badLines.join(', ')}번째 줄은 형식을 알아보지 못해서 빼고 넣어요.</p>}
      <div className="edit-actions">
        <span className="mute small">
          인물 {parsed.names.length}명 · 관계 {parsed.relations.length}개
        </span>
        <button type="button" className="ghost" onClick={() => ref.current?.close()}>
          취소
        </button>
        <button type="button" className="primary" onClick={() => (onApply(text), ref.current?.close())}>
          목록 바꾸기
        </button>
      </div>
    </dialog>
  )
}
