import { useState, type FormEvent } from 'react'
import { ARROW } from '../parse'
import { colorName, colorOf, lineColor, SWATCHES, tooFaint, type Mode } from '../palette'
import { tagOf } from '../look'
import type { Direction, Relation, RelStatus } from '../types'
import { EditIcon, StarIcon, TrashIcon } from './icons'

interface Props {
  relations: Relation[]
  names: string[]
  snapName: string
  mode: Mode
  colorAll: boolean
  /** 흐리게 보일 정도: 'dim'(소속·인물), 'soft'(다른 선 강조 중), ''(그대로) */
  dimRow: (i: number) => '' | 'dim' | 'soft'
  hover: number | null
  onHover: (i: number | null) => void
  onAdd: (r: { a: string; b: string; kind: Direction; label: string }) => void
  onAddPerson: (name: string) => void
  onChange: (i: number, patch: Partial<Relation>) => void
  onDelete: (i: number) => void
  onBulk: () => void
}

const STAR_LIMIT = 6

/** 관계 목록 입력 (docs/DESIGN.md 6-1장). 위에 추가 칸, 아래 한 줄씩. */
export function RelationList(p: Props) {
  const [a, setA] = useState('')
  const [b, setB] = useState('')
  const [dir, setDir] = useState<Direction>('one')
  const [label, setLabel] = useState('')
  const [err, setErr] = useState('')
  const [open, setOpen] = useState<number | null>(null)
  const [editing, setEditing] = useState<number | null>(null)

  const add = (e: FormEvent) => {
    e.preventDefault()
    const A = a.trim()
    const B = b.trim()
    const L = label.trim()
    setErr('')
    if (A && !B && !L) {
      p.onAddPerson(A)
      setA('')
      return
    }
    if (!A || !B || !L) return setErr('인물 A, 인물 B, 관계를 모두 적어 주세요. 인물만 추가하려면 인물 A만 적어요.')
    if (A === B) return setErr('같은 인물끼리는 관계를 만들 수 없어요.')
    p.onAdd({ a: A, b: B, kind: dir, label: L })
    setLabel('')
  }

  const starred = p.relations.filter((r) => r.starred).length
  const labels = [...new Set(p.relations.map((r) => r.label))]

  return (
    <section>
      <div className="sec-head">
        <h2>관계 목록</h2>
        <span className="help-inline">
          {p.relations.length}개 · {p.snapName} 기준
        </span>
        <button type="button" className="link" onClick={p.onBulk}>
          글로 한꺼번에 입력
        </button>
      </div>
      <form className="add-rel" onSubmit={add}>
        <label className="sr">
          <span className="vh">인물 A</span>
          <input list="names" placeholder="인물 A" value={a} onChange={(e) => setA(e.target.value)} />
        </label>
        <label className="sr">
          <span className="vh">방향</span>
          <select value={dir} onChange={(e) => setDir(e.target.value as Direction)}>
            <option value="one">→</option>
            <option value="both">↔</option>
            <option value="none">–</option>
          </select>
        </label>
        <label className="sr">
          <span className="vh">인물 B</span>
          <input list="names" placeholder="인물 B" value={b} onChange={(e) => setB(e.target.value)} />
        </label>
        <label className="sr wide">
          <span className="vh">관계</span>
          <input list="labels" placeholder="관계 (예: 짝사랑)" value={label} onChange={(e) => setLabel(e.target.value)} />
        </label>
        <button type="submit" className="primary">
          추가
        </button>
        <datalist id="names">
          {p.names.map((n) => (
            <option key={n} value={n} />
          ))}
        </datalist>
        <datalist id="labels">
          {labels.map((n) => (
            <option key={n} value={n} />
          ))}
        </datalist>
      </form>
      {err && <p className="warn">{err}</p>}
      {starred > STAR_LIMIT && <p className="note">주요 관계가 많으면 눈에 덜 띄어요. 꼭 필요한 관계만 별표를 남겨 보세요.</p>}

      <ul className="rel-list">
        {p.relations.map((r, i) =>
          editing === i ? (
            <EditRow key={i} r={r} onCancel={() => setEditing(null)} onSave={(patch) => (p.onChange(i, patch), setEditing(null))} />
          ) : (
            <li
              key={i}
              className={`${p.dimRow(i)}${p.hover === i ? ' hot' : ''}`}
              onMouseEnter={() => p.onHover(i)}
              onMouseLeave={() => p.onHover(null)}
            >
              <div className="row">
                <button
                  type="button"
                  className="dot-btn"
                  aria-expanded={open === i}
                  aria-label={`${r.label} 색 바꾸기 (지금 ${colorName(r.color)})`}
                  onClick={() => setOpen(open === i ? null : i)}
                >
                  <span
                    className="dot"
                    style={{
                      background: lineColor(r, p.mode, p.colorAll),
                      boxShadow: open === i ? `0 0 0 2px var(--panel), 0 0 0 4px ${colorOf(r.color, p.mode)}` : undefined,
                    }}
                  />
                </button>
                <span className="text">
                  <span className="who">
                    {r.a} <span className="mute">{ARROW[r.kind]}</span> {r.b}
                  </span>
                  <span className="lbl">
                    {r.label} {tagOf(r) && <span className="mute">· {tagOf(r)}</span>}
                  </span>
                </span>
                <button
                  type="button"
                  className="icon"
                  aria-pressed={r.starred}
                  aria-label={r.starred ? '주요 관계에서 빼기' : '주요 관계로 표시'}
                  title={r.starred ? '주요 관계에서 빼기' : '주요 관계로 표시'}
                  onClick={() => p.onChange(i, { starred: !r.starred })}
                >
                  <StarIcon on={r.starred} />
                </button>
                <button type="button" className="icon" aria-label="수정" title="수정" onClick={() => setEditing(i)}>
                  <EditIcon />
                </button>
                <button type="button" className="icon" aria-label="삭제" title="삭제" onClick={() => p.onDelete(i)}>
                  <TrashIcon />
                </button>
              </div>
              {open === i && <Swatches r={r} mode={p.mode} onPick={(color) => p.onChange(i, { color })} />}
            </li>
          ),
        )}
        {p.relations.length === 0 && <li className="empty-row">아직 관계가 없어요. 위 칸에 적고 "추가"를 눌러요.</li>}
      </ul>
    </section>
  )
}

function Swatches({ r, mode, onPick }: { r: Relation; mode: Mode; onPick: (c: string) => void }) {
  const custom = r.color?.startsWith('#') ? r.color : null
  return (
    <div className="swatches">
      {SWATCHES.map((s) => (
        <button
          key={s.id}
          type="button"
          aria-label={s.name}
          aria-pressed={r.color === s.id}
          title={s.name}
          style={{ background: s[mode], boxShadow: r.color === s.id ? `0 0 0 2px var(--panel), 0 0 0 4px ${s[mode]}` : undefined }}
          onClick={() => onPick(s.id)}
        />
      ))}
      <label className={`pick-own${custom ? ' on' : ''}`}>
        {custom && <i style={{ background: custom }} />}
        직접 고르기
        <input type="color" value={custom ?? '#2a6fd1'} onChange={(e) => onPick(e.target.value)} />
      </label>
      {!r.starred && <p className="note small">별표를 친 주요 관계만 이 색으로 그려져요.</p>}
      {custom && tooFaint(custom) && <p className="warn small">흐려서 잘 안 보일 수 있어요.</p>}
    </div>
  )
}

function EditRow({ r, onSave, onCancel }: { r: Relation; onSave: (p: Partial<Relation>) => void; onCancel: () => void }) {
  const [a, setA] = useState(r.a)
  const [b, setB] = useState(r.b)
  const [kind, setKind] = useState<Direction>(r.kind)
  const [label, setLabel] = useState(r.label)
  const [status, setStatus] = useState<RelStatus>(r.status)
  const ok = a.trim() && b.trim() && label.trim() && a.trim() !== b.trim()
  return (
    <li className="editing">
      <form
        className="add-rel"
        onSubmit={(e) => {
          e.preventDefault()
          if (ok) onSave({ a: a.trim(), b: b.trim(), kind, label: label.trim(), status })
        }}
      >
        <label className="sr">
          <span className="vh">인물 A</span>
          <input list="names" value={a} onChange={(e) => setA(e.target.value)} />
        </label>
        <label className="sr">
          <span className="vh">방향</span>
          <select value={kind} onChange={(e) => setKind(e.target.value as Direction)}>
            <option value="one">→</option>
            <option value="both">↔</option>
            <option value="none">–</option>
          </select>
        </label>
        <label className="sr">
          <span className="vh">인물 B</span>
          <input list="names" value={b} onChange={(e) => setB(e.target.value)} />
        </label>
        <label className="sr wide">
          <span className="vh">관계</span>
          <input value={label} onChange={(e) => setLabel(e.target.value)} />
        </label>
        <label className="sr">
          <span className="vh">상태</span>
          <select value={status} onChange={(e) => setStatus(e.target.value as RelStatus)}>
            <option value="open">모두 앎</option>
            <option value="secret">비밀</option>
            <option value="ended">끝남</option>
          </select>
        </label>
        <div className="edit-actions">
          <button type="button" className="ghost" onClick={onCancel}>
            취소
          </button>
          <button type="submit" className="primary" disabled={!ok}>
            저장
          </button>
        </div>
      </form>
    </li>
  )
}
