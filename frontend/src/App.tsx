import { Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import Login from './pages/Login'
import Policies from './pages/Policies'
import Claims from './pages/Claims'
import { clearToken, getToken } from './api'

function RequireAuth({ children }: { children: React.ReactElement }) {
  if (!getToken()) return <Navigate to="/login" replace />
  return children
}

export default function App() {
  const nav = useNavigate()
  const authed = !!getToken()
  return (
    <>
      <header>
        <div className="brand">ClaimFlow</div>
        {authed && (<>
          <Link to="/policies">Policies</Link>
          <Link to="/claims">Claims</Link>
          <nav><button className="secondary" onClick={() => { clearToken(); nav('/login') }}>Logout</button></nav>
        </>)}
      </header>
      <main>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/policies" element={<RequireAuth><Policies /></RequireAuth>} />
          <Route path="/claims" element={<RequireAuth><Claims /></RequireAuth>} />
          <Route path="*" element={<Navigate to={authed ? '/claims' : '/login'} replace />} />
        </Routes>
      </main>
    </>
  )
}
