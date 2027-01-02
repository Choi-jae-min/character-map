import { WarnIcon } from '../components/icons'
import { Link } from '../router'
import type { SnapshotInfo } from '../types'
import { Modal } from './Modal'

const key = (mapId: number, snapId: number) => `seen:${mapId}:${snapId}`

/** 이 탭에서 이 관계도·시점을 이미 확인했는지 (정책 8장: 탭마다, 관계도·시점마다 한 번). */
export function seen(mapId: number, snapId: number) {
  try {
    return sessionStorage.getItem(key(mapId, snapId)) === '1'
  } catch {
    return false
  }
}

function remember(mapId: number, snapId: number) {
  try {
    sessionStorage.setItem(key(mapId, snapId), '1')
  } catch {
    /* 저장이 막혀 있으면 다음에 또 묻는다 */
  }
}

/**
 * 공개 관계도를 멤버가 아닌 사람이 처음 열 때 (정책 8장). 확인하기 전에는 관계도 내용과 사진을 불러오지 않는다.
 * 회차가 있으면 "○화까지 내용이 있어요", 없으면 스포일러 경고.
 */
export function SpoilerGate(p: { mapId: number; title: string; snap: SnapshotInfo; onOk: () => void }) {
  const ok = () => {
    remember(p.mapId, p.snap.id)
    p.onOk()
  }
  return (
    <Modal title={p.title} onClose={() => {}} dismissable={false}>
      <p className="gate-snap">
        <span className="pill">{p.snap.name} 기준</span>
      </p>
      {p.snap.episode != null ? (
        <p className="gate-text">
          <b>{p.snap.episode}화까지 내용이 있어요</b>
          아직 거기까지 읽지 않았다면 스포일러가 될 수 있어요.
        </p>
      ) : (
        <p className="gate-text" role="alert">
          <WarnIcon /> 몇 화까지의 내용인지 적혀 있지 않아요. 스포일러가 있을 수 있어요.
        </p>
      )}
      <div className="edit-actions">
        <Link to="/" className="ghost">
          돌아가기
        </Link>
        <button type="button" className="primary" onClick={ok} autoFocus>
          확인하고 보기
        </button>
      </div>
    </Modal>
  )
}
