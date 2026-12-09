import { useEffect, useRef, type ReactNode } from 'react'
import './share.css'

/** 가운데 뜨는 창. Esc·바깥으로 닫는다 (dismissable=false면 닫기 없이 버튼으로만). */
export function Modal(p: { title: string; onClose: () => void; children: ReactNode; dismissable?: boolean }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    ref.current?.showModal()
  }, [])
  return (
    <dialog
      ref={ref}
      className="modal"
      aria-labelledby="modal-title"
      onClose={p.onClose}
      onCancel={(e) => p.dismissable === false && e.preventDefault()}
    >
      <h2 id="modal-title">{p.title}</h2>
      {p.children}
    </dialog>
  )
}
