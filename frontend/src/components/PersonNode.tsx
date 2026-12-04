import { Handle, Position, type Node, type NodeProps } from '@xyflow/react'

export type PersonData = {
  name: string
  degree: number
  main: boolean
  dim: boolean
  selected: boolean
}
export type PersonNodeType = Node<PersonData, 'person'>

// 이름으로 정해지는 아바타 색. 같은 이름이면 늘 같은 색.
function hue(name: string) {
  let h = 0
  for (const ch of name) h = (h * 31 + ch.charCodeAt(0)) % 360
  return h
}

export function PersonNode({ data }: NodeProps<PersonNodeType>) {
  const h = hue(data.name)
  const initial = [...data.name.replace(/\s/g, '')][0] ?? '?'
  return (
    <div className={`person${data.main ? ' main' : ''}${data.dim ? ' dim' : ''}${data.selected ? ' picked' : ''}`}>
      {/* 선은 카드 가장자리에서 시작하도록 직접 계산하므로 연결점은 숨겨 둔다 */}
      <Handle type="target" position={Position.Top} className="hidden-handle" />
      <Handle type="source" position={Position.Bottom} className="hidden-handle" />
      <div
        className="avatar"
        style={{ background: `linear-gradient(140deg, hsl(${h} 75% 66%), hsl(${(h + 40) % 360} 70% 52%))` }}
      >
        {initial}
      </div>
      <div className="who">
        <div className="name">{data.name}</div>
        <div className="meta">관계 {data.degree}개</div>
      </div>
    </div>
  )
}
