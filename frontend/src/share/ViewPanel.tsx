import type { Card, Relation } from '../types'
import { Link } from '../router'
import { loginPath } from '../account/session'

const ARROW = { one: '→', both: '↔', none: '-' } as const
const STATUS = { open: '', secret: ' [비밀]', ended: ' [끝남]' } as const

/** 공개 관계도를 읽기만 하는 사람의 옆 칸: 고른 인물 설명과 관계 목록 (고치는 칸 없음). */
export function ViewPanel(p: { owner: string; relations: Relation[]; selected: Card | null; signedIn: boolean; admin?: boolean }) {
  return (
    <div className="view-panel">
      <p className="view-note">
        {p.admin ? (
          <>
            운영자로 <b>{p.owner}</b>님의 관계도를 보고 있어요. 내용은 고칠 수 없고, 정책 위반일 때 아래에서 지우기만 할 수 있어요.
          </>
        ) : (
          <>
            <b>{p.owner}</b>님의 공개 관계도를 보고 있어요. 읽기만 할 수 있고, 최신 내용은 새로고침으로 받아요.
          </>
        )}
        {!p.signedIn && (
          <>
            {' '}
            <Link to={loginPath()}>로그인</Link>하면 내 관계도를 만들 수 있어요.
          </>
        )}
      </p>
      {p.selected && (
        <section aria-label="고른 인물">
          <h2>{p.selected.name}</h2>
          {p.selected.badges && <p className="mute small">{p.selected.badges}</p>}
          {p.selected.description && <p>{p.selected.description}</p>}
        </section>
      )}
      <section aria-labelledby="view-rel">
        <h2 id="view-rel">관계 {p.relations.length}개</h2>
        <ul>
          {p.relations.map((r, i) => (
            <li key={i}>
              {r.a} {ARROW[r.kind]} {r.b} : {r.label}
              {STATUS[r.status]}
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
