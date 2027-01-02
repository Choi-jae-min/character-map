import type { ReactNode } from 'react'
import { ApiError } from '../api'
import { SiteHeader } from '../home/SiteHeader'
import { WarnIcon } from '../components/icons'
import { useTheme } from '../theme'
import '../home/home.css'
import './account.css'

/** 계정 화면 틀 (디자인 16장): 홈 머리줄 + 모눈 바탕 가운데 400px 카드. */
export function AuthCard({ title, children, wide }: { title: string; children: ReactNode; wide?: boolean }) {
  const [mode, toggleTheme] = useTheme()
  return (
    <div className="home">
      <SiteHeader mode={mode} onToggleTheme={toggleTheme} />
      <main className="auth-bg grid-bg">
        <section className={`auth-card${wide ? ' wide' : ''}`} aria-labelledby="auth-title">
          <h2 id="auth-title">{title}</h2>
          {children}
        </section>
      </main>
    </div>
  )
}

/** 오류 글. 색만으로 알리지 않게 앞에 경고 아이콘을 둔다. */
export const FieldError = ({ id, children }: { id?: string; children: ReactNode }) => (
  <div id={id} className="field-error" role="alert">
    <WarnIcon />
    <span>{children}</span>
  </div>
)

/** 이름표가 위에 보이는 입력칸. 오류는 칸 아래 글자로 (색만으로 알리지 않음). */
export function Field(p: {
  label: string
  type?: string
  value: string
  onChange: (v: string) => void
  autoComplete?: string
  hint?: string
  error?: string | null
  autoFocus?: boolean
}) {
  const id = `f-${p.label.replace(/\s+/g, '-')}`
  return (
    <div className="auth-field">
      <label htmlFor={id}>{p.label}</label>
      <input
        id={id}
        type={p.type ?? 'text'}
        value={p.value}
        autoComplete={p.autoComplete}
        autoFocus={p.autoFocus}
        aria-invalid={!!p.error}
        aria-describedby={p.error ? `${id}-err` : p.hint ? `${id}-hint` : undefined}
        onChange={(e) => p.onChange(e.target.value)}
      />
      {p.hint && !p.error && (
        <span id={`${id}-hint`} className="mute small">
          {p.hint}
        </span>
      )}
      {p.error && (
        <FieldError id={`${id}-err`}>{p.error}</FieldError>
      )}
    </div>
  )
}

/** 서버 오류를 글자로. 서버가 준 안내가 아니면(연결 끊김 등) 날 오류 대신 쉬운 말로 */
export const errText = (e: unknown) => (e instanceof ApiError ? e.message : '잠시 문제가 생겼어요. 조금 뒤 다시 해 주세요.')
