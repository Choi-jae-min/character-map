import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@xyflow/react/dist/style.css'
import './styles.css'
import 'pretendard/dist/web/variable/pretendardvariable-dynamic-subset.css'
import App from './App'
import { Home } from './home/Home'
import { LegalPage } from './legal/LegalPage'
import { useRoute } from './router'
import { WorkPage } from './work/WorkPage'
import { LoginPage } from './account/LoginPage'
import { SignupPage } from './account/SignupPage'
import { VerifyPage } from './account/VerifyPage'
import { ForgotPage } from './account/ForgotPage'
import { ResetPage } from './account/ResetPage'
import { AccountPage } from './account/AccountPage'
import { InvitePage } from './account/InvitePage'
import { AdminLoginPage } from './account/AdminLoginPage'

const ACCOUNT = { login: LoginPage, signup: SignupPage, verify: VerifyPage, forgot: ForgotPage, reset: ResetPage, account: AccountPage }

function Root() {
  const route = useRoute()
  if (route.page === 'map') return <App key={route.mapId} mapId={route.mapId} snapId={route.snapId} />
  if (route.page === 'work') return <WorkPage key={route.workId} workId={route.workId} />
  if (route.page === 'invite') return <InvitePage key={route.inviteId} id={route.inviteId} />
  if (route.page === 'admin-login') return <AdminLoginPage />
  if (route.page === 'terms' || route.page === 'privacy') return <LegalPage key={route.page} doc={route.page} />
  if (route.page in ACCOUNT) {
    const Page = ACCOUNT[route.page as keyof typeof ACCOUNT]
    return <Page key={route.page + location.search} />
  }
  return <Home />
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Root />
  </StrictMode>,
)
