import { useEffect, useState } from 'react'
import { api } from '../api'
import { MapIcon, NewWork } from './parts'

type Mine = { id: number; title: string }[]

/** 내가 만든 작품(실제 데이터). 서버에 연결하지 못하면 이 칸은 숨긴다. */
export function MyMaps() {
  const [mine, setMine] = useState<Mine | null>(null)
  useEffect(() => {
    api.works().then(setMine, () => setMine(null))
  }, [])
  if (!mine) return null
  return (
    <section className="x-wrap x-sec" aria-labelledby="h-mine">
      <div className="x-mine">
        <div className="x-sh">
          <h2 id="h-mine">내 관계도</h2>
          <span>{mine.length ? `내가 만든 작품 ${mine.length}개` : '아직 만든 관계도가 없어요'}</span>
        </div>
        <ul>
          {mine.map((w) => (
            <li key={w.id}>
              <a className="x-mw" href={`/map?work=${w.id}`}>
                <MapIcon />
                {w.title}
              </a>
            </li>
          ))}
          <li>
            <NewWork />
          </li>
        </ul>
      </div>
    </section>
  )
}
