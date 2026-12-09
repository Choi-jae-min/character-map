import type { MouseEvent } from 'react'
import { FlagIcon, PhotoIcon } from './icons'

export type PersonView = {
  name: string
  photoUrl: string | null
  affs: { id: number; name: string }[]
  badges: string[]
  main: boolean
  dead: boolean
  dim: boolean
  picked: boolean
  /** 사진 자리에 이름 첫 글자 (사진 없이 내보낼 때, 정책 5장) */
  letter?: boolean
  /** 다른 멤버가 끄는 중이면 그 사람 이름 (DESIGN 9장) */
  by?: string
}

interface Props {
  p: PersonView
  activeAff?: number | null
  onAff?: (id: number) => void
}

/**
 * 인물 카드 (docs/DESIGN.md 4·5·5-1장). 관계도와 내보낸 이미지에서 같이 쓴다.
 * 왼쪽 둥근 네모 썸네일, 오른쪽 이름과 소속 칩(첫 번째만 + 개수), 회색 뱃지.
 */
export function PersonCard({ p, activeAff, onAff }: Props) {
  const first = p.affs[0]
  const cls = ['person', p.main && 'main', p.dim && 'dim', p.dead && 'dead', p.picked && 'picked', p.by && 'remote'].filter(Boolean).join(' ')
  const pickAff = (e: MouseEvent) => {
    e.stopPropagation()
    if (first && onAff) onAff(first.id)
  }
  return (
    <div className={cls}>
      {p.by && <span className="by-tag">{p.by}님</span>}
      <span className="thumb">
        {p.photoUrl ? (
          <img src={p.photoUrl} alt="" draggable={false} />
        ) : p.letter ? (
          <b className="letter">{p.name.slice(0, 1)}</b>
        ) : (
          <PhotoIcon size={p.main ? 24 : 20} />
        )}
      </span>
      <span className="who">
        <span className="name">{p.name}</span>
        {(first || p.badges.length > 0) && (
          <span className="chips">
            {first &&
              (onAff ? (
                <button
                  type="button"
                  className={`aff-chip nodrag${activeAff === first.id ? ' on' : ''}`}
                  aria-pressed={activeAff === first.id}
                  aria-label={`소속 ${first.name} 강조`}
                  onClick={pickAff}
                >
                  <FlagIcon />
                  {first.name}
                </button>
              ) : (
                <span className="aff-chip">
                  <FlagIcon />
                  {first.name}
                </span>
              ))}
            {p.affs.length > 1 && <span className="more">+{p.affs.length - 1}</span>}
            {p.badges.map((b) => (
              <span key={b} className="badge">
                {b}
              </span>
            ))}
          </span>
        )}
      </span>
    </div>
  )
}
