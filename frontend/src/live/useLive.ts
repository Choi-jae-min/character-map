import { useCallback, useEffect, useRef, useState } from 'react'
import type { DragEvent, OpEvent, Replay } from './ops'

/**
 * off: 연결하지 않음(읽기 전용) · connecting: 처음 연결 중 · live: 연결됨
 * offline: 끊겨서 다시 연결 중 · ended: 서버가 끊음 (권한이 바뀜, 다시 붙지 않는다)
 */
export type LiveState = 'off' | 'connecting' | 'live' | 'offline' | 'ended'

/** 서버가 끊은 이유 (live/Hub.java) */
export const ENDED: Record<number, string> = {
  4401: '로그인이 끝났어요. 다시 로그인해 주세요.',
  4403: '이 관계도를 고칠 수 없게 됐어요. 멤버에서 빠졌거나 스스로 나갔어요.',
  4404: '이 관계도가 지워졌어요.',
}

interface Handlers {
  onOp: (e: OpEvent) => void
  onDrag: (d: DragEvent) => void
  /** 놓친 게 너무 많으면 전체를 다시 불러온다 */
  onReload: () => void
  onEnded: (code: number) => void
}

const PING_MS = 20_000
/** 이만큼 아무것도 못 받으면(pong 포함) 끊긴 것으로 보고 다시 붙는다. 브라우저는 죽은 연결을 늦게 알아챈다. */
const DEAD_MS = 45_000
/** 드래그 위치는 1초에 10번만 보낸다 (서버는 20번까지 받는다). */
const DRAG_MS = 100

/**
 * 관계도 하나의 실시간 연결 (/ws/maps/{id}).
 * 끊기면 1·2·4·8·10초 뒤 다시 붙고, 붙으면 마지막으로 받은 seq 다음부터 다시 받는다.
 * 같은 연산을 두 번(HTTP 응답과 알림) 받아도 accept가 한 번만 통과시킨다.
 */
export function useLive(mapId: number, enabled: boolean, since: number, handlers: Handlers) {
  const [state, setState] = useState<LiveState>(enabled ? 'connecting' : 'off')
  const [who, setWho] = useState<string[]>([])
  const h = useRef(handlers)
  h.current = handlers
  const ws = useRef<WebSocket | null>(null)
  const applied = useRef(new Set<number>())
  const upTo = useRef(since)
  const lastDrag = useRef(0)

  /** 처음 보는 seq면 true (적용해도 된다). 이어진 마지막 seq를 기억해 다시 붙을 때 쓴다. */
  const accept = useCallback((e: OpEvent) => {
    if (e.seq <= upTo.current || applied.current.has(e.seq)) return false
    applied.current.add(e.seq)
    while (applied.current.has(upTo.current + 1)) applied.current.delete(++upTo.current)
    return true
  }, [])

  // 관계도를 새로 불러왔으면 그 version부터
  useEffect(() => {
    upTo.current = Math.max(upTo.current, since)
  }, [since])

  useEffect(() => {
    if (!enabled) {
      setState('off')
      return
    }
    setState('connecting')
    let stop = false
    let tries = 0
    let retry: ReturnType<typeof setTimeout> | undefined
    let ping: ReturnType<typeof setInterval> | undefined

    const open = () => {
      const proto = location.protocol === 'https:' ? 'wss' : 'ws'
      const s = new WebSocket(`${proto}://${location.host}/ws/maps/${mapId}`)
      ws.current = s
      let opened = false
      let heard = Date.now()
      s.onopen = () => {
        opened = true
        tries = 0
        heard = Date.now()
        s.send(JSON.stringify({ t: 'hello', after: upTo.current }))
        ping = setInterval(() => {
          if (Date.now() - heard > DEAD_MS) return down(1006)
          if (s.readyState === WebSocket.OPEN) s.send('{"t":"ping"}')
        }, PING_MS)
      }
      s.onmessage = (m) => {
        heard = Date.now()
        const msg = JSON.parse(m.data)
        if (msg.t === 'replay') {
          const r = msg as Replay & { t: string }
          if (r.reload) h.current.onReload()
          else for (const e of r.ops) if (accept(e)) h.current.onOp(e)
          upTo.current = Math.max(upTo.current, r.reload ? r.seq : upTo.current)
          setState('live') // 놓친 것까지 받은 뒤에야 "저장됨"을 보일 수 있다
        } else if (msg.t === 'op') {
          if (accept(msg)) h.current.onOp(msg)
        } else if (msg.t === 'drag') {
          h.current.onDrag(msg)
        } else if (msg.t === 'who') {
          setWho(msg.users)
        }
      }
      let gone = false
      const down = (code: number) => {
        if (gone) return
        gone = true
        clearInterval(ping)
        s.onclose = s.onmessage = null
        if (s.readyState !== WebSocket.CLOSED) s.close()
        if (ws.current === s) ws.current = null
        if (stop) return
        if (ENDED[code]) {
          setState('ended')
          h.current.onEnded(code)
          return
        }
        setState('offline')
        setWho([])
        const again = () => (retry = setTimeout(open, Math.min(10_000, 1000 * 2 ** tries++)))
        if (opened) return again()
        // 붙지도 못했으면 이유를 한 번 묻는다: 로그인이 끝났거나(401) 권한이 없어졌으면(403·404) 그만 붙는다
        fetch(`/api/maps/${mapId}/ops?after=${upTo.current}`, { credentials: 'same-origin' })
          .then((r) => {
            const code = r.status === 401 ? 4401 : r.status === 403 || r.status === 404 ? 4403 : 0
            if (stop) return
            if (code) {
              setState('ended')
              h.current.onEnded(code)
            } else again()
          })
          .catch(again)
      }
      s.onclose = (ev) => down(ev.code)
    }
    open()
    return () => {
      stop = true
      clearTimeout(retry)
      clearInterval(ping)
      ws.current?.close(1000)
      ws.current = null
    }
  }, [mapId, enabled, accept])

  /** 끄는 중인 위치. 1초에 10번까지만 보내고 나머지는 버린다 (놓을 때 position.set으로 저장). */
  const sendDrag = useCallback((snapshotId: number, id: number, x: number, y: number) => {
    const now = Date.now()
    if (now - lastDrag.current < DRAG_MS || ws.current?.readyState !== WebSocket.OPEN) return
    lastDrag.current = now
    ws.current.send(JSON.stringify({ t: 'drag', snapshotId, id, x, y }))
  }, [])

  return { state, who, accept, sendDrag }
}
