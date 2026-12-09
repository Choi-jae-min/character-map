import { flushSync } from 'react-dom'
import { createRoot } from 'react-dom/client'
import { toBlob } from 'html-to-image'
import { LabelPill, LineSvg } from './components/LineEdge'
import { PersonCard, type PersonView } from './components/PersonCard'
import { layoutLines, type Box } from './geometry'
import { buildLooks } from './look'
import { snapLabel } from './api'
import type { Relation, SnapshotInfo } from './types'

interface Params {
  people: PersonView[]
  boxes: Record<string, Box>
  relations: Relation[]
  colorAll: boolean
  workTitle: string
  snap: SnapshotInfo
  /** 사진 넣기 (멤버가 고른 경우만). 끄면 사진 자리에 이름 첫 글자 (정책 5장 이미지 내보내기). */
  photos: boolean
}

const PAD = 56

/**
 * 관계도를 PNG로 저장한다 (docs/DESIGN.md 11장).
 * 보고 있는 모드와 상관없이 항상 밝은 모드로, 강조·흐림 없이 그린다.
 * 아래 띠에 작품 이름, 시점, "이 시점까지의 내용" 안내, 앱 이름.
 */
export async function exportPng(p: Params) {
  const names = Object.keys(p.boxes)
  if (names.length === 0) return
  const minX = Math.min(...names.map((n) => p.boxes[n].x)) - PAD
  const minY = Math.min(...names.map((n) => p.boxes[n].y)) - PAD
  const maxX = Math.max(...names.map((n) => p.boxes[n].x + p.boxes[n].w)) + PAD
  const maxY = Math.max(...names.map((n) => p.boxes[n].y + p.boxes[n].h)) + PAD
  const width = Math.max(720, Math.round(maxX - minX))
  const height = Math.round(maxY - minY)

  const lines = layoutLines(p.relations, p.boxes)
  const looks = buildLooks(lines, p.relations, 'light', p.colorAll, { hover: null, selected: null, members: null })
  const people = p.people.map((x) => ({
    ...x,
    dim: false,
    picked: false,
    photoUrl: p.photos ? x.photoUrl : null,
    letter: !p.photos,
  }))

  const host = document.createElement('div')
  host.style.cssText = `position:fixed;left:-100000px;top:0;width:${width}px;`
  document.body.appendChild(host)
  const root = createRoot(host)
  try {
    flushSync(() =>
      root.render(
        <div className="export theme-light" style={{ width }}>
          <div className="export-map grid-bg" style={{ height }}>
            <div style={{ position: 'absolute', left: -minX, top: -minY }}>
              <svg style={{ position: 'absolute', left: 0, top: 0, overflow: 'visible' }} width={1} height={1} aria-hidden="true">
                {looks.map((l, i) => (
                  <LineSvg key={i} look={l} />
                ))}
              </svg>
              {people
                .filter((x) => p.boxes[x.name])
                .map((x) => (
                  <div key={x.name} style={{ position: 'absolute', left: p.boxes[x.name].x, top: p.boxes[x.name].y }}>
                    <PersonCard p={x} />
                  </div>
                ))}
              {looks.flatMap((l) => l.labels).map((l) => (
                <LabelPill key={l.rel} l={l} />
              ))}
            </div>
          </div>
          <footer className="export-foot" style={{ width }}>
            <b>{p.workTitle}</b>
            <span className="pill">{snapLabel(p.snap)}</span>
            <span className="mute">이 시점까지의 내용이 담겨 있어요</span>
            <span className="mute app">등장인물 관계도로 만듦</span>
          </footer>
        </div>,
      ),
    )
    const el = host.firstElementChild as HTMLElement
    await Promise.all(
      [...el.querySelectorAll('img')].map((img) => (img.complete ? null : new Promise((r) => (img.onload = img.onerror = r)))),
    )
    await document.fonts.ready
    const blob = await toBlob(el, { pixelRatio: 2 })
    if (!blob) throw new Error('그림을 만들지 못했어요')
    const url = URL.createObjectURL(blob)
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
    const a = document.createElement('a')
    a.href = url
    a.download = `${p.workTitle} - ${p.snap.name} 관계도.png`.replace(/[\\/:*?"<>|]/g, '_')
    document.body.appendChild(a)
    a.click()
    a.remove()
  } finally {
    root.unmount()
    host.remove()
  }
}
