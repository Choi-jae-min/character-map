import { Handle, Position, type Node, type NodeProps } from '@xyflow/react'
import { PersonCard, type PersonView } from './PersonCard'

export type PersonData = PersonView & {
  activeAff: number | null
  onAff: (id: number) => void
}
export type PersonNodeType = Node<PersonData, 'person'>

export function PersonNode({ data }: NodeProps<PersonNodeType>) {
  return (
    <>
      {/* 선은 카드 가장자리에서 시작하도록 직접 계산하므로 연결점은 숨겨 둔다 */}
      <Handle type="target" position={Position.Top} className="hidden-handle" />
      <Handle type="source" position={Position.Bottom} className="hidden-handle" />
      <PersonCard p={data} activeAff={data.activeAff} onAff={data.onAff} />
    </>
  )
}
