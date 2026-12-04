import { useEffect, useMemo } from 'react'
import {
  Background,
  BackgroundVariant,
  Controls,
  MarkerType,
  MiniMap,
  ReactFlow,
  useNodesState,
  useReactFlow,
} from '@xyflow/react'
import { CATEGORY_BY_ID } from '../categories'
import type { Parsed, Point } from '../types'
import { PersonNode, type PersonNodeType } from './PersonNode'
import { RelationEdge, type RelationEdgeType } from './RelationEdge'

const nodeTypes = { person: PersonNode }
const edgeTypes = { relation: RelationEdge }

interface Props {
  parsed: Parsed
  positions: Record<string, Point>
  selected: string | null
  onSelect: (name: string | null) => void
  onMove: (name: string, p: Point) => void
  fitKey: number
}

export function RelationMap({ parsed, positions, selected, onSelect, onMove, fitKey }: Props) {
  const { fitView } = useReactFlow()

  const degree = useMemo(() => {
    const d = new Map(parsed.names.map((n) => [n, 0]))
    for (const r of parsed.relations) {
      d.set(r.a, (d.get(r.a) ?? 0) + 1)
      d.set(r.b, (d.get(r.b) ?? 0) + 1)
    }
    return d
  }, [parsed])

  const related = useMemo(() => {
    if (!selected) return null
    const s = new Set([selected])
    for (const r of parsed.relations) {
      if (r.a === selected) s.add(r.b)
      if (r.b === selected) s.add(r.a)
    }
    return s
  }, [parsed, selected])

  const computedNodes = useMemo<PersonNodeType[]>(() => {
    const top = Math.max(1, ...degree.values())
    return parsed.names
      .filter((n) => positions[n])
      .map((name) => ({
        id: name,
        type: 'person',
        position: positions[name],
        data: {
          name,
          degree: degree.get(name) ?? 0,
          main: (degree.get(name) ?? 0) >= Math.max(3, top * 0.6),
          dim: related !== null && !related.has(name),
          selected: name === selected,
        },
      }))
  }, [parsed, positions, degree, related, selected])

  const [nodes, setNodes, onNodesChange] = useNodesState<PersonNodeType>(computedNodes)
  useEffect(() => setNodes(computedNodes), [computedNodes, setNodes])

  const edges = useMemo<RelationEdgeType[]>(() => {
    const groups = new Map<string, number[]>()
    parsed.relations.forEach((r, i) => {
      const key = [r.a, r.b].sort().join('\u0000')
      groups.set(key, [...(groups.get(key) ?? []), i])
    })
    return parsed.relations.map((r, i) => {
      const group = groups.get([r.a, r.b].sort().join('\u0000'))!
      const k = group.indexOf(i)
      const color = CATEGORY_BY_ID[r.cat].color
      const arrow = { type: MarkerType.ArrowClosed, color, width: 16, height: 16 }
      return {
        id: `e${i}`,
        source: r.a,
        target: r.b,
        type: 'relation',
        markerEnd: r.kind === 'none' ? undefined : arrow,
        markerStart: r.kind === 'both' ? arrow : undefined,
        data: {
          label: r.label,
          cat: r.cat,
          offset: k - (group.length - 1) / 2,
          flip: r.a > r.b,
          dim: selected !== null && r.a !== selected && r.b !== selected,
        },
      }
    })
  }, [parsed, selected])

  useEffect(() => {
    const t = setTimeout(() => fitView({ padding: 0.18, duration: 400 }), 60)
    return () => clearTimeout(t)
  }, [fitKey, fitView])

  return (
    <ReactFlow
      nodes={nodes}
      edges={edges}
      nodeTypes={nodeTypes}
      edgeTypes={edgeTypes}
      onNodesChange={onNodesChange}
      onNodeClick={(_, n) => onSelect(n.id === selected ? null : n.id)}
      onPaneClick={() => onSelect(null)}
      onNodeDragStop={(_, n) => onMove(n.id, { x: Math.round(n.position.x), y: Math.round(n.position.y) })}
      nodesConnectable={false}
      minZoom={0.2}
      fitView
      fitViewOptions={{ padding: 0.18 }}
      colorMode="system"
    >
      <Background variant={BackgroundVariant.Dots} gap={22} size={1.4} />
      <MiniMap pannable zoomable nodeStrokeWidth={3} />
      <Controls showInteractive={false} />
    </ReactFlow>
  )
}
