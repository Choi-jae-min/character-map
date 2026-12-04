import { useState, type FormEvent } from 'react'
import { CATEGORIES, CATEGORY_BY_ID } from '../categories'
import type { Parsed } from '../types'

interface Props {
  text: string
  onText: (t: string) => void
  parsed: Parsed
  selected: string | null
}

export function Sidebar({ text, onText, parsed, selected }: Props) {
  const [a, setA] = useState('')
  const [b, setB] = useState('')
  const [dir, setDir] = useState('→')
  const [cat, setCat] = useState('')
  const [label, setLabel] = useState('')

  const addLine = (e: FormEvent) => {
    e.preventDefault()
    if (!a.trim() || !b.trim() || !label.trim()) return
    const line = `${a.trim()} ${dir} ${b.trim()} : ${label.trim()}${cat ? ` [${cat}]` : ''}`
    onText(text.replace(/\s*$/, '') + '\n' + line)
    setLabel('')
  }

  const counts = Object.fromEntries(CATEGORIES.map((c) => [c.id, 0]))
  parsed.relations.forEach((r) => counts[r.cat]++)
  const mine = selected ? parsed.relations.filter((r) => r.a === selected || r.b === selected) : []

  return (
    <aside className="sidebar">
      <section>
        <h2>관계 입력</h2>
        <p className="help">
          한 줄에 하나씩 <b>인물 → 인물 : 관계</b>로 적어요. 앞사람이 뒷사람에게 어떤 사람인지 쓰면 돼요. 서로 같은 관계면{' '}
          <b>↔</b>, 방향이 없으면 <b>-</b>. 색은 관계 말을 보고 자동으로 정해지고, 바꾸려면 끝에 <b>[적]</b> 같은 표시를 붙여요.
        </p>
        <textarea value={text} onChange={(e) => onText(e.target.value)} spellCheck={false} aria-label="관계 입력" />
        {parsed.badLines.length > 0 && (
          <p className="warn">{parsed.badLines.join(', ')}번째 줄은 형식을 알아보지 못했어요.</p>
        )}
      </section>

      <section>
        <h2>빠르게 추가</h2>
        <form className="quick" onSubmit={addLine}>
          <input list="names" placeholder="인물 A" value={a} onChange={(e) => setA(e.target.value)} aria-label="인물 A" />
          <input list="names" placeholder="인물 B" value={b} onChange={(e) => setB(e.target.value)} aria-label="인물 B" />
          <select value={dir} onChange={(e) => setDir(e.target.value)} aria-label="방향">
            <option value="→">A → B</option>
            <option value="↔">서로 (↔)</option>
            <option value="-">방향 없음</option>
          </select>
          <select value={cat} onChange={(e) => setCat(e.target.value)} aria-label="관계 종류">
            <option value="">색 자동</option>
            {CATEGORIES.map((c) => (
              <option key={c.id}>{c.name}</option>
            ))}
          </select>
          <input className="full" placeholder="관계 (예: 스승, 짝사랑, 라이벌)" value={label} onChange={(e) => setLabel(e.target.value)} aria-label="관계" />
          <button className="full" type="submit">관계 추가</button>
          <datalist id="names">
            {parsed.names.map((n) => (
              <option key={n} value={n} />
            ))}
          </datalist>
        </form>
      </section>

      <section>
        <h2>관계 색</h2>
        <div className="legend">
          {CATEGORIES.map((c) => (
            <span key={c.id}>
              <i style={{ background: c.color }} />
              {c.name} {counts[c.id]}
            </span>
          ))}
        </div>
      </section>

      <section className="detail">
        {selected ? (
          <>
            <h2>
              {selected}의 관계 {mine.length}개
            </h2>
            <ul>
              {mine.map((r, i) => {
                const other = r.a === selected ? r.b : r.a
                const dirText = r.kind === 'both' ? '서로' : r.kind === 'none' ? '' : r.a === selected ? '→' : '←'
                return (
                  <li key={i}>
                    <i style={{ background: CATEGORY_BY_ID[r.cat].color }} />
                    <span>
                      <b>{other}</b> · {r.label}
                    </span>
                    <span className="dir">{dirText}</span>
                  </li>
                )
              })}
              {mine.length === 0 && <li>아직 관계가 없어요.</li>}
            </ul>
            <p className="help">빈 곳을 누르면 전체 보기로 돌아가요.</p>
          </>
        ) : (
          <>
            <h2>한눈에 보기</h2>
            <p className="help">
              인물 {parsed.names.length}명, 관계 {parsed.relations.length}개. 인물을 누르면 그 사람의 관계만 밝게 보이고, 카드를
              끌어서 옮기면 위치가 저장돼요.
            </p>
          </>
        )}
      </section>
    </aside>
  )
}
