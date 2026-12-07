import { useEffect, useState } from 'react'
import type { Mode } from './palette'

const KEY = 'character-map:theme'

/** 처음에는 기기 설정을 따르고, 사용자가 고르면 그 값을 기억한다. */
export function useTheme(): [Mode, () => void] {
  const media = window.matchMedia('(prefers-color-scheme: dark)')
  const [chosen, setChosen] = useState<Mode | null>(() => {
    const v = localStorage.getItem(KEY)
    return v === 'light' || v === 'dark' ? v : null
  })
  const [system, setSystem] = useState<Mode>(media.matches ? 'dark' : 'light')
  useEffect(() => {
    const on = (e: MediaQueryListEvent) => setSystem(e.matches ? 'dark' : 'light')
    media.addEventListener('change', on)
    return () => media.removeEventListener('change', on)
  }, [media])
  const mode = chosen ?? system
  useEffect(() => {
    document.documentElement.dataset.theme = mode
  }, [mode])
  const toggle = () => {
    const next = mode === 'dark' ? 'light' : 'dark'
    localStorage.setItem(KEY, next)
    setChosen(next)
  }
  return [mode, toggle]
}
