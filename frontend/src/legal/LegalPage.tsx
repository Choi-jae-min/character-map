import { useTheme } from '../theme'
import { SiteHeader } from '../home/SiteHeader'
import { Markdown } from './markdown'
import terms from '../../../docs/legal/terms.md?raw'
import privacy from '../../../docs/legal/privacy.md?raw'
import '../home/home.css'
import './legal.css'

const DOCS = { terms, privacy }

/** 이용약관·개인정보처리방침 (정책 17장). 원문은 docs/legal/ 한 곳에만 둔다. */
export function LegalPage({ doc }: { doc: keyof typeof DOCS }) {
  const [mode, toggleTheme] = useTheme()
  return (
    <div className="home">
      <SiteHeader mode={mode} onToggleTheme={toggleTheme} />
      <p className="draft-band" role="note">
        초안이에요. 법률 검토가 필요하고, 검토 전에는 바뀔 수 있어요.
      </p>
      <article className="legal">
        <Markdown text={DOCS[doc]} />
      </article>
    </div>
  )
}
