// 공개 관계도 보기 부하: 비회원이 확인 창 → 관계도 → 시점 → 사진 10장 (정책 2·8장).
// 사진은 private, no-cache + ETag라 실제로는 304가 많지만, 여기서는 매번 본문까지 받는다 (가장 나쁜 경우).
import http from 'k6/http'
import { check } from 'k6'

const BASE = __ENV.BASE || 'http://cm-load-api:8080'
const MAP = Number(__ENV.MAP || 2)
const SNAP = Number(__ENV.SNAP || 2)

export const options = {
  scenarios: { view: { executor: 'constant-vus', vus: Number(__ENV.VUS || 20), duration: __ENV.DURATION || '30s' } },
  thresholds: { http_req_failed: ['rate<0.01'] },
}

export default function () {
  check(http.get(`${BASE}/api/maps/${MAP}/brief`, { tags: { name: 'brief' } }), { brief: (r) => r.status === 200 })
  check(http.get(`${BASE}/api/maps/${MAP}`, { tags: { name: 'map' } }), { map: (r) => r.status === 200 })
  check(http.get(`${BASE}/api/snapshots/${SNAP}`, { tags: { name: 'snapshot' } }), { snapshot: (r) => r.status === 200 })
  const photos = []
  for (let i = 0; i < 10; i++) photos.push(['GET', `${BASE}/api/snapshots/${SNAP}/photo?name=${encodeURIComponent('인물' + i)}&v=1`, null, { tags: { name: 'photo' } }])
  for (const r of http.batch(photos)) check(r, { photo: (x) => x.status === 200 })
}
