import { useState } from 'react'
import { api } from '../api'

type Policy = { id:number; policyNumber:string; insuredName:string; registrationNumber:string; mobile?:string; coverType:string; startDate:string; endDate:string; branchId:number; idv:number }

export default function Policies() {
  const [companyId, setCompanyId] = useState('1')
  const [policyNumber, setPolicyNumber] = useState('')
  const [registration, setRegistration] = useState('')
  const [mobile, setMobile] = useState('')
  const [rows, setRows] = useState<Policy[]>([])
  const [msg, setMsg] = useState('')
  const [err, setErr] = useState('')
  const [file, setFile] = useState<File | null>(null)

  async function search(e?: React.FormEvent) {
    e?.preventDefault(); setErr(''); setMsg('')
    const params = new URLSearchParams({ companyId })
    if (policyNumber) params.set('policyNumber', policyNumber)
    if (registration) params.set('registration', registration)
    if (mobile) params.set('mobile', mobile)
    try { setRows(await api(`/api/v1/policies/search?${params.toString()}`)) }
    catch (e:any) { setErr(e.message) }
  }

  async function upload() {
    if (!file) { setErr('Choose a CSV file first'); return }
    setErr(''); setMsg('')
    const fd = new FormData()
    fd.append('companyId', companyId)
    fd.append('file', file)
    try {
      const batch = await api('/api/v1/policy-imports', { method: 'POST', body: fd })
      setMsg(`Import ${batch.status}: total=${batch.totalRows} loaded=${batch.loadedCount} corrected=${batch.correctedCount} unchanged=${batch.unchangedCount} leftOut=${batch.leftOutCount}`)
    } catch (e:any) { setErr(e.message) }
  }

  return (
    <>
      <div className="card">
        <h2>Import policies (CSV)</h2>
        <div className="row">
          <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
          <div><label>CSV file (SGI format)</label><input type="file" accept=".csv" onChange={e=>setFile(e.target.files?.[0]||null)} /></div>
        </div>
        <button onClick={upload}>Upload & import</button>
        {msg && <div className="ok">{msg}</div>}
        {err && <div className="error">{err}</div>}
        <p className="small">Expected headers include POL_NO, INSURED, MOBILE, REG_NO, MAKE_MODEL, MFG_YR, IDV, COVER, START_DT, END_DT, BRANCH, NCB, ADDON.</p>
      </div>

      <div className="card">
        <h2>Search policies</h2>
        <form onSubmit={search}>
          <div className="row">
            <div><label>Policy number</label><input value={policyNumber} onChange={e=>setPolicyNumber(e.target.value)} /></div>
            <div><label>Registration</label><input value={registration} onChange={e=>setRegistration(e.target.value)} /></div>
            <div><label>Mobile</label><input value={mobile} onChange={e=>setMobile(e.target.value)} /></div>
          </div>
          <button type="submit">Search</button>
        </form>
        <table style={{marginTop:12}}>
          <thead><tr><th>ID</th><th>Policy #</th><th>Insured</th><th>Reg No</th><th>Mobile</th><th>Cover</th><th>Period</th><th>IDV</th></tr></thead>
          <tbody>
            {rows.map(p => <tr key={p.id}><td>{p.id}</td><td>{p.policyNumber}</td><td>{p.insuredName}</td><td>{p.registrationNumber}</td><td>{p.mobile||''}</td><td>{p.coverType}</td><td>{p.startDate} to {p.endDate}</td><td>{p.idv}</td></tr>)}
            {rows.length===0 && <tr><td colSpan={8} className="small">No results.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
