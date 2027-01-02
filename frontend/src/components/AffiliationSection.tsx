import { useState, type FormEvent } from 'react'
import type { Affiliation } from '../types'
import { FlagIcon, PlusIcon } from './icons'

interface Props {
  affiliations: Affiliation[]
  counts: Map<number, number>
  active: number | null
  onPick: (id: number) => void
  onAdd: (name: string) => void
  onRename: (id: number, name: string) => void
  onDelete: (a: Affiliation) => void
}

/** 오른쪽 패널의 "소속" 목록. 누르면 그 소속만 강조, "관리"에서 이름 바꾸기·지우기. */
export function AffiliationSection(p: Props) {
  const [manage, setManage] = useState(false)
  const [adding, setAdding] = useState(false)
  const [name, setName] = useState('')
  const add = (e: FormEvent) => {
    e.preventDefault()
    if (name.trim()) p.onAdd(name.trim())
    setName('')
    setAdding(false)
  }
  return (
    <section>
      <div className="sec-head">
        <h2>소속</h2>
        <span className="help-inline">누르면 그 소속만 강조</span>
        {p.affiliations.length > 0 && (
          <button type="button" className="link" aria-pressed={manage} onClick={() => setManage(!manage)}>
            {manage ? '관리 끝' : '관리'}
          </button>
        )}
      </div>
      {manage ? (
        <ul className="aff-manage">
          {p.affiliations.map((a) => (
            <li key={a.id}>
              <label className="sr">
                <span className="vh">{a.name} 이름</span>
                <input
                  defaultValue={a.name}
                  onBlur={(e) => {
                    const v = e.target.value.trim()
                    if (v && v !== a.name) p.onRename(a.id, v)
                    else e.target.value = a.name
                  }}
                  onKeyDown={(e) => e.key === 'Enter' && e.currentTarget.blur()}
                />
              </label>
              <span className="mute small">{p.counts.get(a.id) ?? 0}명</span>
              <button type="button" className="link danger" onClick={() => p.onDelete(a)}>
                지우기
              </button>
            </li>
          ))}
          <li className="mute small">이름을 바꾸면 이 작품의 모든 시점에 같이 바뀌어요.</li>
        </ul>
      ) : (
        <div className="aff-list">
          {p.affiliations.map((a) => (
            <button key={a.id} type="button" aria-pressed={p.active === a.id} className={p.active === a.id ? 'on' : ''} onClick={() => p.onPick(a.id)}>
              <FlagIcon size={16} />
              {a.name} <span className="count">{p.counts.get(a.id) ?? 0}</span>
            </button>
          ))}
          {adding ? (
            <form onSubmit={add} className="aff-add">
              <label className="sr">
                <span className="vh">새 소속 이름</span>
                <input autoFocus placeholder="새 소속 이름" value={name} onChange={(e) => setName(e.target.value)} onBlur={add} />
              </label>
            </form>
          ) : (
            <button type="button" className="dashed" onClick={() => setAdding(true)}>
              <PlusIcon size={16} />
              소속 추가
            </button>
          )}
        </div>
      )}
    </section>
  )
}
