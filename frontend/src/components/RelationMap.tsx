import { useEffect, useMemo, type MutableRefObject } from 'react'
import { ReactFlow, useNodesState, useReactFlow, useStore, type ReactFlowState } from '@xyflow/react'
import { CARD_H, CARD_W } from '../layout'
import { layoutLines, type Box } from '../geometry'
import { buildLooks, type Focus } from '../look'
import type { Mode } from '../palette'
import type { Point, Relation } from '../types'
import { PersonNode, type PersonNodeType } from './PersonNode'
import { LineEdge, type LineEdgeType } from './LineEdge'
import type { PersonView } from './PersonCard'
import { FitIcon, MinusIcon, PlusIcon } from './icons'

const nodeTypes = { person: PersonNode }
const edgeTypes = { line: LineEdge }

interface Props {
  people: PersonView[]
  positions: Record<string, Point>
  relations: Relation[]
  mode: Mode
  colorAll: boolean
  focus: Focus
  activeAff: number | null
  onHover: (rel: number | null) => void
  onSelect: (name: string | null) => void
  onAff: (id: number) => void
  onMove: (name: string, p: Point) => void
  /** 끄는 중 (다른 멤버 화면에 보이기만, 저장하지 않음) */
  onDrag?: (name: string, p: Point) => void
  /** 끌어서 옮기기 (읽기 전용이면 끔) */
  draggable?: boolean
  fitKey: number
  boxesRef: MutableRefObject<Record<string, Box>>
}

// 카드 실제 크기와 위치를 문자열 하나로 뽑아서, 바뀔 때만 다시 계산한다
const boxKey = (s: ReactFlowState) => {
  let out = ''
  for (const n of s.nodeLookup.values()) {
    const { x, y } = n.internals.positionAbsolute
    out += `${n.id}\u0001${Math.round(x)}\u0001${Math.round(y)}\u0001${n.measured.width ?? CARD_W}\u0001${n.measured.height ?? CARD_H}\u0002`
  }
  return out
}

export function RelationMap(props: Props) {
  const { people, positions, relations, mode, colorAll, focus, activeAff, onHover, onSelect, onAff, onMove, fitKey, boxesRef } = props
  const { fitView, zoomIn, zoomOut } = useReactFlow()

  const computedNodes = useMemo<PersonNodeType[]>(
    () =>
      people
        .filter((p) => positions[p.name])
        .map((p) => ({ id: p.name, type: 'person', position: positions[p.name], data: { ...p, activeAff, onAff } })),
    [people, positions, activeAff, onAff],
  )
  const [nodes, setNodes, onNodesChange] = useNodesState<PersonNodeType>(computedNodes)
  // 다른 멤버의 움직임이 들어와도 내가 끄는 중인 카드는 손 밑에 그대로 둔다
  useEffect(
    () =>
      setNodes((prev) => {
        const dragging = new Map(prev.filter((n) => n.dragging).map((n) => [n.id, n]))
        return computedNodes.map((n) => {
          const d = dragging.get(n.id)
          return d ? { ...n, position: d.position, dragging: true } : n
        })
      }),
    [computedNodes, setNodes],
  )

  const key = useStore(boxKey)
  const boxes = useMemo(() => {
    const b: Record<string, Box> = {}
    for (const part of key.split('\u0002')) {
      if (!part) continue
      const [id, x, y, w, h] = part.split('\u0001')
      b[id] = { x: +x, y: +y, w: +w, h: +h }
    }
    return b
  }, [key])
  boxesRef.current = boxes

  const lines = useMemo(() => layoutLines(relations, boxes), [relations, boxes])
  const edges = useMemo<LineEdgeType[]>(() => {
    const looks = buildLooks(lines, relations, mode, colorAll, focus)
    return lines.map((ln, i) => ({
      id: ln.id,
      source: ln.a,
      target: ln.b,
      type: 'line',
      selectable: false,
      focusable: false,
      data: { ...looks[i], onHover, firstRel: ln.rels[0] },
    }))
  }, [lines, relations, mode, colorAll, focus, onHover])

  useEffect(() => {
    const t = setTimeout(() => fitView({ padding: 0.15, duration: 400 }), 80)
    return () => clearTimeout(t)
  }, [fitKey, fitView])

  return (
    <ReactFlow
      nodes={nodes}
      edges={edges}
      nodeTypes={nodeTypes}
      edgeTypes={edgeTypes}
      onNodesChange={onNodesChange}
      onNodeClick={(_, n) => onSelect(n.id)}
      onPaneClick={() => onSelect(null)}
      nodesDraggable={props.draggable ?? true}
      onNodeDrag={(_, n) => props.onDrag?.(n.id, { x: Math.round(n.position.x), y: Math.round(n.position.y) })}
      onNodeDragStop={(_, n) => onMove(n.id, { x: Math.round(n.position.x), y: Math.round(n.position.y) })}
      nodesConnectable={false}
      elevateEdgesOnSelect={false}
      minZoom={0.2}
      maxZoom={2.5}
      fitView
      fitViewOptions={{ padding: 0.15 }}
      colorMode={mode}
      proOptions={{ hideAttribution: true }}
    >
      <div className="zoom" role="group" aria-label="확대·축소">
        <button type="button" aria-label="확대" onClick={() => zoomIn({ duration: 200 })}>
          <PlusIcon />
        </button>
        <button type="button" aria-label="축소" onClick={() => zoomOut({ duration: 200 })}>
          <MinusIcon />
        </button>
        <button type="button" aria-label="전체 보기" onClick={() => fitView({ padding: 0.15, duration: 300 })}>
          <FitIcon />
        </button>
      </div>
    </ReactFlow>
  )
}
