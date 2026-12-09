import type { ReactNode } from 'react'

/**
 * 약관 문서용 아주 작은 마크다운 그리기. 제목(#), 목록(-), 표(|), 인용(>), 굵게(**), 코드(`), 링크([](…))만 안다.
 * 우리가 쓴 docs/legal/*.md 만 그리므로 HTML은 받지 않는다.
 */
export function Markdown({ text }: { text: string }) {
  const out: ReactNode[] = []
  const lines = text.replace(/\r/g, '').split('\n')
  let i = 0
  while (i < lines.length) {
    const line = lines[i]
    if (!line.trim()) {
      i++
      continue
    }
    const h = line.match(/^(#{1,3}) (.*)$/)
    if (h) {
      const Tag = (['h1', 'h2', 'h3'] as const)[h[1].length - 1]
      out.push(<Tag key={i}>{inline(h[2])}</Tag>)
      i++
      continue
    }
    const block = (test: (l: string) => boolean) => {
      const rows: string[] = []
      while (i < lines.length && test(lines[i])) rows.push(lines[i++])
      return rows
    }
    if (line.startsWith('>')) {
      const rows = block((l) => l.startsWith('>'))
      out.push(<blockquote key={i}>{inline(rows.map((r) => r.replace(/^>\s?/, '')).join(' '))}</blockquote>)
    } else if (line.startsWith('|')) {
      const rows = block((l) => l.startsWith('|')).map((r) => r.split('|').slice(1, -1).map((c) => c.trim()))
      const [head, , ...body] = rows
      out.push(
        <div key={i} className="table-wrap">
          <table>
            <thead>
              <tr>{head.map((c, k) => <th key={k}>{inline(c)}</th>)}</tr>
            </thead>
            <tbody>
              {body.map((r, k) => (
                <tr key={k}>{r.map((c, j) => <td key={j}>{inline(c)}</td>)}</tr>
              ))}
            </tbody>
          </table>
        </div>,
      )
    } else if (/^\s*- /.test(line)) {
      const rows = block((l) => /^\s*- /.test(l))
      out.push(
        <ul key={i}>
          {rows.map((r, k) => (
            <li key={k} style={{ marginLeft: (r.length - r.trimStart().length) * 8 }}>
              {inline(r.trim().slice(2))}
            </li>
          ))}
        </ul>,
      )
    } else {
      const rows = block((l) => !!l.trim() && !/^(#|>|\||\s*- )/.test(l))
      out.push(<p key={i}>{inline(rows.join(' '))}</p>)
    }
  }
  return <>{out}</>
}

function inline(s: string): ReactNode[] {
  const parts = s.split(/(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))/g)
  return parts.map((p, k) => {
    if (p.startsWith('**')) return <b key={k}>{p.slice(2, -2)}</b>
    if (p.startsWith('`')) return <code key={k}>{p.slice(1, -1)}</code>
    const m = p.match(/^\[([^\]]+)\]\(([^)]+)\)$/)
    if (m) return <span key={k}>{m[1]}</span>
    return p
  })
}
