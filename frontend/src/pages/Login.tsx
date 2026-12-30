import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, setToken } from '../api'

export default function Login() {
  const [username, setUsername] = useState('admin')
  const [password, setPassword] = useState('Admin@123')
  const [err, setErr] = useState('')
  const nav = useNavigate()

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setErr('')
    try {
      const data = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) })
      setToken(data.accessToken)
      nav('/claims')
    } catch (e: any) { setErr(e.message || 'Login failed') }
  }

  return (
    <div className="card" style={{ maxWidth: 420 }}>
      <h2>Login</h2>
      <form onSubmit={submit}>
        <label>Username</label>
        <input value={username} onChange={e => setUsername(e.target.value)} />
        <label>Password</label>
        <input type="password" value={password} onChange={e => setPassword(e.target.value)} />
        <div><button type="submit">Sign in</button></div>
        {err && <div className="error">{err}</div>}
      </form>
      <p className="small">Use a user that exists in app_user (e.g. admin / Admin@123 if you created it).</p>
    </div>
  )
}
