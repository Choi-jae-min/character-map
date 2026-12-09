// 실시간 공동 편집 부하 (정책 5장). docs/load/README.md 참고.
// 연결마다 회원 한 명(lu001…). 3명이 관계도 하나를 같이 고친다.
// 2초 동안 카드를 끌며 1초에 10번 위치를 보내고(저장 안 함), 놓을 때 position.set 연산 하나를 저장한다.
import http from 'k6/http'
import ws from 'k6/ws'
import { check } from 'k6'
import { Counter, Trend } from 'k6/metrics'

const BASE = __ENV.BASE || 'http://cm-load-api:8080'
const ORIGIN = __ENV.ORIGIN || BASE
const CONNS = Number(__ENV.CONNS || 3)
const SECONDS = Number(__ENV.SECONDS || 60)
const FIRST_MAP = Number(__ENV.FIRST_MAP || 2)

export const options = {
  scenarios: { live: { executor: 'per-vu-iterations', vus: CONNS, iterations: 1, maxDuration: `${SECONDS + 60}s` } },
  thresholds: { op_saved: ['p(95)<500'], checks: ['rate>0.99'] },
}

const opSaved = new Trend('op_saved', true) // 놓기 → 저장 응답
const opFanout = new Trend('op_fanout', true) // 놓기 → 다른 멤버가 알림을 받음
const dragsSent = new Counter('drag_sent')
const dragsSeen = new Counter('drag_seen')
const opsSeen = new Counter('op_seen')
const conflicts = new Counter('op_conflict')

export default function () {
  const vu = __VU
  const user = 'lu' + String(vu).padStart(3, '0')
  const mapId = FIRST_MAP + Math.floor((vu - 1) / 3)
  // 접속 IP마다 로그인 제한(5분 20번)이 있어 연결마다 다른 주소로 (앞단 Caddy가 붙이는 머리글과 같다)
  const ip = { 'X-Forwarded-For': `10.50.${Math.floor(vu / 250)}.${vu % 250}` }
  http.get(`${BASE}/api/auth/me`, { headers: ip })
  const xsrf = () => http.cookieJar().cookiesForURL(BASE)['XSRF-TOKEN'][0]
  const login = http.post(`${BASE}/api/auth/login`, JSON.stringify({ username: user, password: 'pass-word-1' }),
    { headers: { ...ip, 'Content-Type': 'application/json', 'X-XSRF-TOKEN': xsrf() } })
  check(login, { 'login 200': (r) => r.status === 200 })
  const map = http.get(`${BASE}/api/maps/${mapId}`, { headers: ip }).json()
  const snapId = map.snapshots[0].id
  const snap = http.get(`${BASE}/api/snapshots/${snapId}`, { headers: ip }).json()
  const card = snap.cards[(vu - 1) % 3] // 셋이 서로 다른 카드를 끈다
  const jar = http.cookieJar().cookiesForURL(BASE)
  const cookie = Object.entries(jar).map(([k, v]) => `${k}=${v[0]}`).join('; ')

  const res = ws.connect(`${BASE.replace('http', 'ws')}/ws/maps/${mapId}`, { headers: { Origin: ORIGIN, Cookie: cookie } }, (s) => {
    let x = card.x
    let tick = 0
    s.on('open', () => s.send(JSON.stringify({ t: 'hello', after: map.version })))
    s.on('message', (raw) => {
      const m = JSON.parse(raw)
      if (m.t === 'drag') dragsSeen.add(1)
      if (m.t === 'op') {
        opsSeen.add(1)
        if (m.by !== user && m.clientOpId) opFanout.add(Date.now() - Number(m.clientOpId.split('-')[0]))
      }
    })
    // 100ms마다: 2초 끌기(위치 20번) → 놓기(저장 1번) → 1초 쉬기
    s.setInterval(() => {
      tick++
      const phase = tick % 30
      if (phase < 20) {
        x += 3
        s.send(JSON.stringify({ t: 'drag', snapshotId: snapId, id: card.id, x, y: card.y }))
        dragsSent.add(1)
      } else if (phase === 20) {
        const t0 = Date.now()
        const r = http.post(`${BASE}/api/maps/${mapId}/ops`,
          JSON.stringify({ clientOpId: `${t0}-${vu}-${tick}`, type: 'position.set', id: card.id, x, y: card.y }),
          { headers: { ...ip, 'Content-Type': 'application/json', 'X-XSRF-TOKEN': xsrf() }, tags: { name: 'op' } })
        opSaved.add(Date.now() - t0)
        if (r.status === 409) conflicts.add(1)
        if (r.status !== 200 && __ENV.DEBUG) console.log(r.status, r.body)
        check(r, { 'op 200': (x) => x.status === 200 })
      }
    }, 100)
    s.setInterval(() => s.send('{"t":"ping"}'), 20000)
    s.setTimeout(() => s.close(), SECONDS * 1000)
  })
  check(res, { 'ws 101': (r) => r && r.status === 101 })
}
