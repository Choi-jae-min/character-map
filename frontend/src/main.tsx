import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@xyflow/react/dist/style.css'
import './styles.css'
import App from './App'
import { Home } from './home/Home'
import { useRoute } from './router'

function Root() {
  const route = useRoute()
  if (route.page === 'map') return <App key={route.workId} workId={route.workId} snapId={route.snapId} />
  return <Home />
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Root />
  </StrictMode>,
)
