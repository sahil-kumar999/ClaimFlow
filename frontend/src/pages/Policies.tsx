import { useMemo, useState } from 'react'
import { UploadCloud, Search, FileText, CheckCircle2, XCircle, Clock, RefreshCw } from 'lucide-react'
import { api, type Policy, type ImportBatch } from '../api'

function statusBadge(status: string) {
  const s = status?.toUpperCase()
  if (s === 'COMPLETE') return <span className="badge green"><CheckCircle2 size={12} style={{marginRight:6}} />COMPLETE</span>
  if (s === 'FAILED') return <span className="badge red"><XCircle size={12} style={{marginRight:6}} />FAILED</span>
  if (s === 'RUNNING' || s === 'PENDING') return <span className="badge amber"><Clock size={12} style={{marginRight:6}} />{s}</span>
  return <span className="badge gray">{status}</span>
}

export default function Policies() {
  const [companyId, setCompanyId] = useState('1')
  const [policyNumber, setPolicyNumber] = useState('')
  const [registration, setRegistration] = useState('')
  const [mobile, setMobile] = useState('')
  const [rows, setRows] = useState<Policy[]>([])
  const [msg, setMsg] = useState('')
  const [err, setErr] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [busy, setBusy] = useState(false)
  const [lastBatch, setLastBatch] = useState<ImportBatch | null>(null)

  async function search(e?: React.FormEvent) {
    e?.preventDefault(); setErr(''); setMsg('')
    const params = new URLSearchParams({ companyId })
    if (policyNumber) params.set('policyNumber', policyNumber)
    if (registration) params.set('registration', registration)
    if (mobile) params.set('mobile', mobile)
    try { setRows(await api(`/api/v1/policies/search?${params.toString()}`)) }
    catch (e:any) { setErr(e.message) }
  }

  async function pollBatch(id: number) {
    for (let i = 0; i < 120; i++) {
      const b: ImportBatch = await api(`/api/v1/policy-imports/${id}?companyId=${encodeURIComponent(companyId)}`)
      setLastBatch(b)
      if (b.status === 'PENDING' || b.status === 'RUNNING') {
        setMsg(`Import ${b.status.toLowerCase()}... (batch #${b.id})`)
        await new Promise(r => setTimeout(r, 1500))
        continue
      }
      if (b.status === 'FAILED') throw new Error(b.errorMessage || 'Import failed')
      setMsg(`Import completed (batch #${b.id}).`)
      return
    }
    throw new Error('Import is still running. Refresh batch status later.')
  }

  async function upload() {
    if (!file) { setErr('Choose a CSV file first'); return }
    setErr(''); setMsg(''); setBusy(true)
    const fd = new FormData()
    fd.append('companyId', companyId)
    fd.append('file', file)
    try {
      const batch: ImportBatch = await api('/api/v1/policy-imports', { method: 'POST', body: fd })
      setLastBatch(batch)
      if (batch.status === 'COMPLETE') setMsg(`Import completed (batch #${batch.id}).`)
      else await pollBatch(batch.id)
      await search()
    } catch (e:any) { setErr(e.message) }
    finally { setBusy(false) }
  }

  const stats = useMemo(() => ([
    { label: 'Loaded', value: lastBatch?.loadedCount ?? '-', tone: 'green' },
    { label: 'Corrected', value: lastBatch?.correctedCount ?? '-', tone: 'blue' },
    { label: 'Unchanged', value: lastBatch?.unchangedCount ?? '-', tone: 'amber' },
    { label: 'Left out', value: lastBatch?.leftOutCount ?? '-', tone: 'red' },
  ]), [lastBatch])

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Policy Imports</h1>
          <p>Upload SGI motor policy CSV files and search imported policy records.</p>
        </div>
        <div className="btn-row" style={{marginTop:0}}>
          <button className="btn secondary" onClick={() => search()}><RefreshCw size={16} /> Refresh search</button>
        </div>
      </div>

      <div className="stats-grid">
        {stats.map(s => (
          <div className="stat-card" key={s.label}>
            <div className="stat-top"><div className="stat-label">{s.label}</div><div className={`stat-icon ${s.tone}` as any}><FileText size={18} /></div></div>
            <div className="stat-value">{s.value as any}</div>
            <div className="stat-note">Last import batch result</div>
          </div>
        ))}
      </div>

      <div className="split">
        <div className="panel">
          <div className="panel-head"><div><h2>Import CSV</h2><p>Background import with status polling and duplicate-file detection.</p></div>{lastBatch && statusBadge(lastBatch.status)}</div>
          <div className="panel-body">
            <div className="form-grid">
              <div>
                <label>Company ID</label>
                <input value={companyId} onChange={e=>setCompanyId(e.target.value)} />
              </div>
              <div className="span-2">
                <label>CSV file (SGI format)</label>
                <div className="upload-box">
                  <input type="file" accept=".csv" onChange={e=>setFile(e.target.files?.[0]||null)} />
                  <div className="file-name">{file ? <>Selected: <strong>{file.name}</strong> ({Math.round(file.size/1024)} KB)</> : 'Choose a policy CSV file to upload.'}</div>
                </div>
              </div>
            </div>
            <div className="btn-row">
              <button className="btn" onClick={upload} disabled={busy}><UploadCloud size={16} /> {busy ? 'Importing...' : 'Upload & import'}</button>
            </div>
            {msg && <div className="alert ok">{msg}</div>}
            {err && <div className="alert error">{err}</div>}
            <div className="alert info" style={{marginTop:16}}>
              Expected headers: <span className="small">POL_NO, INSURED, MOBILE, REG_NO, MAKE_MODEL, MFG_YR, IDV, COVER, START_DT, END_DT, BRANCH, NCB, ADDON</span>. Identical completed files (same company + SHA-256) are detected and not re-imported.
            </div>
          </div>
        </div>

        <div className="panel">
          <div className="panel-head"><div><h2>Last batch details</h2><p>Summary of the most recent import action.</p></div></div>
          <div className="panel-body">
            {lastBatch ? (
              <div className="kv">
                <div className="k">Batch ID</div><div>#{lastBatch.id}</div>
                <div className="k">Status</div><div>{statusBadge(lastBatch.status)}</div>
                <div className="k">Total rows</div><div>{lastBatch.totalRows}</div>
                <div className="k">Loaded</div><div>{lastBatch.loadedCount}</div>
                <div className="k">Corrected</div><div>{lastBatch.correctedCount}</div>
                <div className="k">Unchanged</div><div>{lastBatch.unchangedCount}</div>
                <div className="k">Left out</div><div>{lastBatch.leftOutCount}</div>
                <div className="k">Error</div><div style={{whiteSpace:'normal'}}>{lastBatch.errorMessage || '-'}</div>
              </div>
            ) : <div className="empty">No import run in this session yet.</div>}
          </div>
        </div>
      </div>

      <div className="panel">
        <div className="panel-head"><div><h2>Search policies</h2><p>Find imported policy records by policy number, registration or mobile.</p></div></div>
        <div className="panel-body">
          <form onSubmit={search}>
            <div className="form-grid">
              <div><label>Policy number</label><input value={policyNumber} onChange={e=>setPolicyNumber(e.target.value)} placeholder="e.g. SGI/PNQ/..." /></div>
              <div><label>Registration number</label><input value={registration} onChange={e=>setRegistration(e.target.value)} placeholder="e.g. MH12..." /></div>
              <div><label>Mobile</label><input value={mobile} onChange={e=>setMobile(e.target.value)} placeholder="10-digit mobile" /></div>
              <div style={{display:'flex',alignItems:'end'}}><button className="btn" type="submit"><Search size={16} /> Search</button></div>
            </div>
          </form>
        </div>
        <div className="table-wrap">
          <table className="data-table">
            <thead><tr><th>ID</th><th>Policy #</th><th>Insured</th><th>Reg No</th><th>Mobile</th><th>Cover</th><th>Period</th><th>IDV</th></tr></thead>
            <tbody>
              {rows.map(p => <tr key={p.id}><td>{p.id}</td><td style={{fontWeight:600}}>{p.policyNumber}</td><td>{p.insuredName}</td><td>{p.registrationNumber}</td><td>{p.mobile||'-'}</td><td><span className="badge blue">{p.coverType}</span></td><td>{p.startDate} to {p.endDate}</td><td>? {Number(p.idv).toLocaleString('en-IN')}</td></tr>)}
              {rows.length===0 && <tr><td colSpan={8}><div className="empty">No policy results. Try searching by policy number, registration or mobile.</div></td></tr>}
            </tbody>
          </table>
        </div>
      </div>
    </>
  )
}
