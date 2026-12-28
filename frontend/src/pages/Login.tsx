import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Shield, Lock, User, ArrowRight, CheckCircle2 } from 'lucide-react'
import { api, setToken } from '../api'

export default function Login() {
  const [username, setUsername] = useState('admin')
  const [password, setPassword] = useState('Admin@123')
  const [err, setErr] = useState('')
  const [loading, setLoading] = useState(false)
  const nav = useNavigate()

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setErr(''); setLoading(true)
    try {
      const data = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) })
      setToken(data.accessToken)
      nav('/claims')
    } catch (e: any) { setErr(e.message || 'Login failed') }
    finally { setLoading(false) }
  }

  return (
    <div className="login-wrap">
      <div className="login-hero">
        <div>
          <div className="hero-badge"><Shield size={16} /> ClaimFlow by Sahyadri General Insurance</div>
          <h1>Motor claims operations, made clear and controlled.</h1>
          <p>Register claims, assign surveyors, assess damage and track every stage from registration to settlement in one secure workspace.</p>
          <div className="hero-points">
            <div className="hero-point"><CheckCircle2 size={20} /><div><strong>Company-scoped access</strong><span>Users see and act only within their authorized company data.</span></div></div>
            <div className="hero-point"><CheckCircle2 size={20} /><div><strong>Structured claim workflow</strong><span>Stage rules, approvals and audit-friendly actions built into the process.</span></div></div>
            <div className="hero-point"><CheckCircle2 size={20} /><div><strong>Policy-driven registration</strong><span>Import SGI policy data and register claims against verified policy records.</span></div></div>
          </div>
        </div>
        <div className="small" style={{color:'rgba(255,255,255,.72)'}}>© 2026 ClaimFlow • Internal claims management system</div>
      </div>
      <div className="login-panel">
        <div className="login-card">
          <h2>Sign in</h2>
          <p>Use your ClaimFlow account to continue.</p>
          <form onSubmit={submit}>
            <div className="field">
              <label>Username</label>
              <div className="search-wrap" style={{minWidth:0}}>
                <User size={16} />
                <input value={username} onChange={e => setUsername(e.target.value)} placeholder="Enter username" autoComplete="username" />
              </div>
            </div>
            <div className="field">
              <label>Password</label>
              <div className="search-wrap" style={{minWidth:0}}>
                <Lock size={16} />
                <input type="password" value={password} onChange={e => setPassword(e.target.value)} placeholder="Enter password" autoComplete="current-password" />
              </div>
            </div>
            {err && <div className="alert error">{err}</div>}
            <button className="btn login-btn" type="submit" disabled={loading}>{loading ? 'Signing in...' : 'Sign in'} {!loading && <ArrowRight size={16} />}</button>
          </form>
          <div className="login-note"><strong>Demo access:</strong> admin / Admin@123 (SGI). Ensure the backend is running on port 8080.</div>
        </div>
      </div>
    </div>
  )
}
