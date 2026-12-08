import { StrictMode, lazy, Suspense } from 'react'
import { createRoot } from 'react-dom/client'
import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'
import '@xyflow/react/dist/style.css'
import './styles.css'
import Landing from './landing/Landing'

// 주소에 따라 화면을 고른다. "/"는 랜딩, 그 밖은 관계도.
// 관계도 화면은 무거워서(React Flow 등) 랜딩에서는 불러오지 않는다.
const MapApp = lazy(() => import('./App'))

const isLanding = window.location.pathname === '/'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {isLanding ? (
      <Landing />
    ) : (
      <Suspense fallback={null}>
        <MapApp />
      </Suspense>
    )}
  </StrictMode>,
)
