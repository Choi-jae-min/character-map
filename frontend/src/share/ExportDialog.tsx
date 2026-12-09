import { useState } from 'react'
import { Modal } from './Modal'

/**
 * 이미지로 저장 (정책 5장). 멤버에게만 "사진 넣기"가 보이고 기본은 꺼져 있다.
 * 켜면 권리 안내를 보여 준다. 멤버가 아니면 이 칸 없이 사진 없이 저장한다.
 */
export function ExportDialog(p: { member: boolean; onExport: (photos: boolean) => void; onClose: () => void }) {
  const [photos, setPhotos] = useState(false)
  return (
    <Modal title="이미지로 저장" onClose={p.onClose}>
      <p className="mute small">밝은 모드 PNG로 저장해요. 작품 이름과 시점(회차)이 이미지 아래에 들어가요.</p>
      {p.member ? (
        <>
          <label className="auth-check">
            <input type="checkbox" checked={photos} onChange={(e) => setPhotos(e.target.checked)} />
            <span>사진 넣기</span>
          </label>
          {photos && (
            <p className="share-note" role="note">
              사진은 다른 사람에게 보여 줄 권리가 없을 수 있어요. 올릴 곳의 규칙과 권리를 확인해 주세요.
            </p>
          )}
        </>
      ) : (
        <p className="share-note">사진 없이 이름 첫 글자로 저장해요.</p>
      )}
      <div className="edit-actions">
        <button type="button" className="ghost" onClick={p.onClose}>
          취소
        </button>
        <button type="button" className="primary" onClick={() => p.onExport(p.member && photos)}>
          저장
        </button>
      </div>
    </Modal>
  )
}
