import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { ClipboardList, FileSpreadsheet, LayoutDashboard, LogOut, ShieldCheck } from 'lucide-react'
import Login from './pages/Login'
import Policies from './pages/Policies'
import Claims from './pages/Claims'
import { clearToken, getToken, parseJwt } from './api'

function RequireAuth({ children }: { children: JSX.Element }) {
  if (!getToken()) return <Navigate to="/login" replace />
  return children
}

function Shell({ children, title, subtitle }: { children: React.ReactNode; title: string; subtitle: string }) {
  const nav = useNavigate()
  const loc = useLocation()
  const token = getToken()
  const payload = token ? parseJwt(token) : null
  const username = payload?.sub || 'User'
  const item = (to: string, label: string, Icon: any) => (
    <Link to={to} className={`nav-item ${loc.pathname === to ? 'active' : ''}`}>
      <Icon size={18} /><span>{label}</span>
    </Link>
  )
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">CF</div>
          <div>
            <div className="brand-name">ClaimFlow</div>
            <div className="brand-sub">Motor Claims Platform</div>
          </div>
        </div>
        <nav className="side-nav">
          {item('/claims', 'Claims Dashboard', LayoutDashboard)}
          {item('/policies', 'Policy Imports', FileSpreadsheet)}
          <div className="nav-item" style={{opacity:.65,cursor:'default'}}><ClipboardList size={18} /><span>Assessments</span></div>
        </nav>
        <div className="sidebar-foot">
          <div className="user-chip">
            <div className="avatar">{String(username).slice(0,2).toUpperCase()}</div>
            <div>
              <div className="user-name">{username}</div>
              <div className="user-role">Signed in</div>
            </div>
          </div>
          <button className="ghost-btn" onClick={() => { clearToken(); nav('/login') }}><LogOut size={16} /> Logout</button>
        </div>
      </aside>
      <div className="main-wrap">
        <header className="topbar">
          <div>
            <div className="page-title">{title}</div>
            <div className="page-sub">{subtitle}</div>
          </div>
          <div className="topbar-right">
            <span className="env-pill"><ShieldCheck size={14} style={{verticalAlign:'-2px'}} /> Secure Workspace</span>
            <span>Sahyadri General Insurance</span>
          </div>
        </header>
        <main className="content">{children}</main>
      </div>
    </div>
  )
}

export default function App() {
  const authed = !!getToken()
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/claims" element={<RequireAuth><Shell title="Claims Dashboard" subtitle="Register, track and assess motor claims"><Claims /></Shell></RequireAuth>} />
      <Route path="/policies" element={<RequireAuth><Shell title="Policy Imports" subtitle="Import SGI policy CSV files and search policy records"><Policies /></Shell></RequireAuth>} />
      <Route path="*" element={<Navigate to={authed ? '/claims' : '/login'} replace />} />
    </Routes>
  )
}
