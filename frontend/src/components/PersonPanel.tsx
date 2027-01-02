import { useRef, useState, type FormEvent } from 'react'
import type { Affiliation, Card } from '../types'
import { ArrowUpIcon, CloseIcon, FlagIcon, PhotoIcon } from './icons'

interface Props {
  card: Card
  photoUrl: string | null
  degree: number
  isMain: boolean
  autoMain: boolean
  affiliations: Affiliation[]
  activeAff: number | null
  onAff: (id: number) => void
  onSave: (patch: Partial<Card>) => void
  onAddAffiliation: (name: string) => Promise<Affiliation>
  onPhoto: (file: File) => void
  onRemovePhoto: () => void
  onDelete: () => void
}

/** 인물을 눌렀을 때 오른쪽 패널 위쪽에 나오는 칸 (docs/DESIGN.md 4·5-1·6장). */
export function PersonPanel(p: Props) {
  const { card } = p
  const file = useRef<HTMLInputElement>(null)
  const [affInput, setAffInput] = useState('')
  const byId = new Map(p.affiliations.map((a) => [a.id, a]))
  const mine = card.affiliations.map((id) => byId.get(id)).filter((a): a is Affiliation => !!a)

  const addAff = async (e: FormEvent) => {
    e.preventDefault()
    const name = affInput.trim()
    if (!name) return
    const a = await p.onAddAffiliation(name)
    if (!card.affiliations.includes(a.id)) p.onSave({ affiliations: [...card.affiliations, a.id] })
    setAffInput('')
  }
  const move = (id: number) => p.onSave({ affiliations: [id, ...card.affiliations.filter((x) => x !== id)] })
  const remove = (id: number) => p.onSave({ affiliations: card.affiliations.filter((x) => x !== id) })

  return (
    <section className="person-panel" aria-label={`${card.name} 정보`}>
      <div className="pp-head">
        <span className="thumb big">{p.photoUrl ? <img src={p.photoUrl} alt="" /> : <PhotoIcon />}</span>
        <div className="pp-name">
          <b>{card.name}</b>
          <span className="mute">관계 {p.degree}개</span>
        </div>
        <div className="pp-photo">
          <button type="button" className="small-btn" onClick={() => file.current?.click()}>
            사진 올리기
          </button>
          {p.photoUrl && (
            <button type="button" className="link" onClick={p.onRemovePhoto}>
              사진 지우기
            </button>
          )}
          <input
            ref={file}
            type="file"
            accept="image/*"
            hidden
            onChange={(e) => {
              const f = e.target.files?.[0]
              if (f) p.onPhoto(f)
              e.target.value = ''
            }}
          />
        </div>
      </div>

      <div className="pp-row">
        <button type="button" className="small-btn" aria-pressed={p.isMain} onClick={() => p.onSave({ main: !p.isMain })}>
          {p.isMain ? '주요 인물 표시 해제' : '주요 인물로 표시'}
        </button>
        <span className="mute small">
          {card.main === null ? '관계 수로 자동' : '직접 정함'}
          {card.main !== null && (
            <>
              {' · '}
              <button type="button" className="link" onClick={() => p.onSave({ main: null })}>
                자동으로 ({p.autoMain ? '주요' : '보통'})
              </button>
            </>
          )}
        </span>
      </div>

      <div className="pp-affs">
        <span className="mute small">소속</span>
        {mine.map((a, i) => (
          <span key={a.id} className={`aff-tag${p.activeAff === a.id ? ' on' : ''}`}>
            <button type="button" aria-pressed={p.activeAff === a.id} onClick={() => p.onAff(a.id)} title="이 소속만 강조">
              <FlagIcon size={16} />
              {a.name}
            </button>
            {i > 0 && (
              <button type="button" className="mini" aria-label={`${a.name}을 맨 앞으로`} title="맨 앞으로 (카드에 보이게)" onClick={() => move(a.id)}>
                <ArrowUpIcon size={16} />
              </button>
            )}
            <button type="button" className="mini" aria-label={`${a.name} 소속 빼기`} title="빼기" onClick={() => remove(a.id)}>
              <CloseIcon size={16} />
            </button>
          </span>
        ))}
        <form onSubmit={addAff} className="aff-add">
          <label className="sr">
            <span className="vh">소속 추가</span>
            <input list="aff-names" placeholder="소속 추가" value={affInput} onChange={(e) => setAffInput(e.target.value)} />
          </label>
          <datalist id="aff-names">
            {p.affiliations.map((a) => (
              <option key={a.id} value={a.name} />
            ))}
          </datalist>
        </form>
      </div>

      <label className="field">
        <span className="mute small">뱃지 (쉼표로 구분, 예: 주인공, 사망)</span>
        <input
          key={`b-${card.name}`}
          defaultValue={card.badges ?? ''}
          onBlur={(e) => e.target.value !== (card.badges ?? '') && p.onSave({ badges: e.target.value })}
        />
      </label>
      <label className="field">
        <span className="mute small">설명 (내 메모예요. 본문을 길게 옮겨 적는 곳은 아니에요)</span>
        <textarea
          key={`d-${card.name}`}
          rows={3}
          defaultValue={card.description ?? ''}
          onBlur={(e) => e.target.value !== (card.description ?? '') && p.onSave({ description: e.target.value })}
        />
      </label>
      <div className="pp-foot">
        <span className="mute small">빈 곳을 누르면 전체 보기로 돌아가요.</span>
        <button type="button" className="link danger" onClick={p.onDelete}>
          인물 지우기
        </button>
      </div>
    </section>
  )
}
