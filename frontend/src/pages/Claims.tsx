import { useEffect, useMemo, useState } from 'react'
import { PlusCircle, RefreshCw, Search, UserPlus, ArrowRightLeft, ClipboardCheck, BadgeCheck, AlertTriangle } from 'lucide-react'
import { api, type Claim } from '../api'

const STAGES = ['SURVEY_ASSIGNED','INSPECTED','ASSESSED','APPROVED','REJECTED','REPAIRED','SETTLED','CLOSED','CANCELLED']
const REASONS = ['','POLICY_NOT_IN_FORCE','NOT_COVERED','LATE_INTIMATION','FRAUD_SUSPECTED','INSUFFICIENT_DOCUMENTS','DUPLICATE_CLAIM','OTHER']

function stageBadge(stage: string) {
  const s = stage?.toUpperCase()
  const map: Record<string,string> = { REGISTERED:'blue', SURVEY_ASSIGNED:'violet', INSPECTED:'amber', ASSESSED:'amber', APPROVED:'green', REJECTED:'red', REPAIRED:'blue', SETTLED:'green', CLOSED:'gray', CANCELLED:'red' }
  return <span className={`badge ${map[s] || 'gray'}`}>{s}</span>
}

export default function Claims() {
  const [companyId, setCompanyId] = useState('1')
  const [claims, setClaims] = useState<Claim[]>([])
  const [err, setErr] = useState('')
  const [msg, setMsg] = useState('')
  const [loading, setLoading] = useState(false)
  const [q, setQ] = useState('')
  const [stageFilter, setStageFilter] = useState('ALL')
  const [tab, setTab] = useState<'list'|'register'|'actions'|'assessment'>('list')

  const [policyId, setPolicyId] = useState('')
  const [dateOfLoss, setDateOfLoss] = useState('')
  const [reportedOn, setReportedOn] = useState('')
  const [regNo, setRegNo] = useState('')
  const [vehicleClass, setVehicleClass] = useState('CAR')
  const [engineCc, setEngineCc] = useState('')
  const [incidentNote, setIncidentNote] = useState('Accident reported')
  const [managerNote, setManagerNote] = useState('')
  const [settlementMode, setSettlementMode] = useState('REIMBURSEMENT')

  const [actId, setActId] = useState('')
  const [surveyorId, setSurveyorId] = useState('')
  const [toStage, setToStage] = useState('SURVEY_ASSIGNED')
  const [note, setNote] = useState('')
  const [reason, setReason] = useState('')

  const [assessClaimId, setAssessClaimId] = useState('')
  const [zeroDep, setZeroDep] = useState(false)
  const [volExcess, setVolExcess] = useState('0')
  const [linesJson, setLinesJson] = useState('[{"lineType":"PART","partName":"Front bumper","material":"PLASTIC","claimed":8500,"remarks":""},{"lineType":"LABOUR","partName":"Bumper fitment","claimed":1200}]')
  const [assessment, setAssessment] = useState<any>(null)
  const [approvalNote, setApprovalNote] = useState('')

  async function load() {
    setErr(''); setLoading(true)
    try { setClaims(await api(`/api/v1/claims?companyId=${companyId}&limit=100`)) }
    catch (e:any) { setErr(e.message) }
    finally { setLoading(false) }
  }
  useEffect(() => { load() }, [])

  async function register(e: React.FormEvent) {
    e.preventDefault(); setErr(''); setMsg('')
    try {
      const body = { companyId: Number(companyId), policyId: Number(policyId), dateOfLoss, reportedOn, registrationNumber: regNo,
        vehicleClass, engineCc: engineCc? Number(engineCc): null, voluntaryExcess: 0, managerNote: managerNote || null, incidentNote, garageName: null, settlementMode }
      const c = await api('/api/v1/claims', { method:'POST', body: JSON.stringify(body) })
      setMsg(`Claim registered: ${c.claimNumber} (ID ${c.id})`)
      setActId(String(c.id)); setAssessClaimId(String(c.id))
      await load(); setTab('list')
    } catch (e:any) { setErr(e.message) }
  }

  async function assign() {
    setErr(''); setMsg('')
    try { const c = await api(`/api/v1/claims/${actId}/assign-surveyor?companyId=${companyId}`, { method:'POST', body: JSON.stringify({ surveyorId: Number(surveyorId) }) }); setMsg(`Surveyor assigned on ${c.claimNumber}`); await load() }
    catch (e:any) { setErr(e.message) }
  }
  async function transition() {
    setErr(''); setMsg('')
    try { const c = await api(`/api/v1/claims/${actId}/transition?companyId=${companyId}`, { method:'POST', body: JSON.stringify({ toStage, reason: reason || null, note }) }); setMsg(`Claim ${c.claimNumber} moved to ${c.stage}`); await load() }
    catch (e:any) { setErr(e.message) }
  }
  async function createAssessment() {
    setErr(''); setMsg('')
    try {
      const lines = JSON.parse(linesJson)
      const body = { zeroDepApplied: zeroDep, voluntaryExcessOverride: volExcess === '' ? null : Number(volExcess), lines }
      const a = await api(`/api/v1/claims/${assessClaimId}/assessments?companyId=${companyId}`, { method:'POST', body: JSON.stringify(body) })
      setAssessment(a); setMsg(`Assessment v${a.versionNo} created. Payable ?${Number(a.payable).toLocaleString('en-IN')}${a.stopped ? ' (STOPPED)' : ''}`); await load()
    } catch (e:any) { setErr(e.message) }
  }
  async function loadAssessment() {
    setErr(''); setMsg('')
    try { const a = await api(`/api/v1/claims/${assessClaimId}/assessments/latest?companyId=${companyId}`); setAssessment(a); setMsg(`Loaded assessment v${a.versionNo}`) }
    catch (e:any) { setErr(e.message) }
  }
  async function approve() {
    setErr(''); setMsg('')
    try { const r = await api(`/api/v1/claims/${assessClaimId}/approve?companyId=${companyId}`, { method:'POST', body: JSON.stringify({ note: approvalNote }) }); setMsg(`Claim ${r.claimId} ${r.status}`); await load() }
    catch (e:any) { setErr(e.message) }
  }

  const filtered = useMemo(() => claims.filter(c => {
    const hay = `${c.id} ${c.claimNumber} ${c.registrationNumber} ${c.stage} ${c.policyId}`.toLowerCase()
    return (!q || hay.includes(q.toLowerCase())) && (stageFilter === 'ALL' || c.stage === stageFilter)
  }), [claims, q, stageFilter])

  const stats = useMemo(() => {
    const total = claims.length
    const pending = claims.filter(c => ['REGISTERED','SURVEY_ASSIGNED','INSPECTED','ASSESSED'].includes(c.stage)).length
    const approved = claims.filter(c => ['APPROVED','REPAIRED','SETTLED'].includes(c.stage)).length
    const rejected = claims.filter(c => ['REJECTED','CANCELLED'].includes(c.stage)).length
    return { total, pending, approved, rejected }
  }, [claims])

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Claims Dashboard</h1>
          <p>Monitor claim status, register new claims and manage approvals.</p>
        </div>
        <div className="btn-row" style={{marginTop:0}}>
          <button className="btn secondary" onClick={load}><RefreshCw size={16} /> Refresh</button>
          <button className="btn" onClick={() => setTab('register')}><PlusCircle size={16} /> New claim</button>
        </div>
      </div>

      <div className="stats-grid">
        <div className="stat-card"><div className="stat-top"><div className="stat-label">Total claims</div><div className="stat-icon blue"><ClipboardCheck size={18} /></div></div><div className="stat-value">{stats.total}</div><div className="stat-note">All claims in company</div></div>
        <div className="stat-card"><div className="stat-top"><div className="stat-label">Pending / In progress</div><div className="stat-icon amber"><AlertTriangle size={18} /></div></div><div className="stat-value">{stats.pending}</div><div className="stat-note">Registered to assessed</div></div>
        <div className="stat-card"><div className="stat-top"><div className="stat-label">Approved / Settling</div><div className="stat-icon green"><BadgeCheck size={18} /></div></div><div className="stat-value">{stats.approved}</div><div className="stat-note">Approved, repaired or settled</div></div>
        <div className="stat-card"><div className="stat-top"><div className="stat-label">Rejected / Cancelled</div><div className="stat-icon red"><ArrowRightLeft size={18} /></div></div><div className="stat-value">{stats.rejected}</div><div className="stat-note">Needs review or closed out</div></div>
      </div>

      {msg && <div className="alert ok" style={{marginBottom:16}}>{msg}</div>}
      {err && <div className="alert error" style={{marginBottom:16}}><strong>Action failed: </strong>{err}</div>}

      <div className="panel">
        <div className="panel-head">
          <div><h2>Claims workspace</h2><p>Use tabs to view claims, register a new claim, take actions, or manage assessment.</p></div>
          <div className="btn-row" style={{marginTop:0}}>
            {(['list','register','actions','assessment'] as const).map(t => (
              <button key={t} className={`btn ${tab===t?'':'secondary'}`} onClick={()=>setTab(t)}>{t==='list'?'Claims list':t==='register'?'Register claim':t==='actions'?'Claim actions':'Assessment'}</button>
            ))}
          </div>
        </div>

        {tab === 'list' && (
          <>
            <div className="panel-body" style={{paddingBottom:0}}>
              <div className="toolbar">
                <div className="search-wrap"><Search size={16} /><input value={q} onChange={e=>setQ(e.target.value)} placeholder="Search by claim no, reg no, policy, ID..." /></div>
                <div style={{minWidth:220}}><select value={stageFilter} onChange={e=>setStageFilter(e.target.value)}><option value="ALL">All stages</option>{['REGISTERED',...STAGES].map(s=><option key={s} value={s}>{s}</option>)}</select></div>
                <div style={{minWidth:140}}><label style={{marginBottom:4}}>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
              </div>
            </div>
            <div className="table-wrap">
              <table className="data-table">
                <thead><tr><th>ID</th><th>Claim #</th><th>Stage</th><th>Policy</th><th>Reg No</th><th>Loss</th><th>Reported</th><th>Surveyor</th><th>Action</th></tr></thead>
                <tbody>
                  {filtered.map(c => (
                    <tr key={c.id}>
                      <td>{c.id}</td><td style={{fontWeight:600}}>{c.claimNumber}</td><td>{stageBadge(c.stage)}</td><td>{c.policyId}</td><td>{c.registrationNumber}</td><td>{c.dateOfLoss}</td><td>{c.reportedOn}</td><td>{c.assignedSurveyorId ?? '-'}</td>
                      <td><button className="btn secondary" style={{padding:'6px 10px',fontSize:12}} onClick={()=>{setActId(String(c.id)); setAssessClaimId(String(c.id)); setTab('actions')}}>Manage</button></td>
                    </tr>
                  ))}
                  {!loading && filtered.length===0 && <tr><td colSpan={9}><div className="empty">No claims found for the selected filters.</div></td></tr>}
                  {loading && <tr><td colSpan={9}><div className="empty">Loading claims...</div></td></tr>}
                </tbody>
              </table>
            </div>
          </>
        )}

        {tab === 'register' && (
          <div className="panel-body">
            <form onSubmit={register}>
              <div className="form-grid">
                <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
                <div><label>Policy ID *</label><input value={policyId} onChange={e=>setPolicyId(e.target.value)} placeholder="Policy ID from policy search" required /></div>
                <div><label>Date of loss *</label><input type="date" value={dateOfLoss} onChange={e=>setDateOfLoss(e.target.value)} required /></div>
                <div><label>Reported on *</label><input type="date" value={reportedOn} onChange={e=>setReportedOn(e.target.value)} required /></div>
                <div><label>Registration number *</label><input value={regNo} onChange={e=>setRegNo(e.target.value)} placeholder="MH12..." required /></div>
                <div><label>Vehicle class</label><select value={vehicleClass} onChange={e=>setVehicleClass(e.target.value)}><option value="CAR">CAR</option><option value="TWO_WHEELER">TWO_WHEELER</option></select></div>
                <div><label>Engine CC</label><input value={engineCc} onChange={e=>setEngineCc(e.target.value)} placeholder="e.g. 1200" /></div>
                <div><label>Settlement mode</label><select value={settlementMode} onChange={e=>setSettlementMode(e.target.value)}><option value="REIMBURSEMENT">REIMBURSEMENT</option><option value="CASHLESS">CASHLESS</option></select></div>
                <div className="span-2"><label>Incident note *</label><textarea value={incidentNote} onChange={e=>setIncidentNote(e.target.value)} required /></div>
                <div className="span-2"><label>Manager note (required if reported &gt; 7 days late)</label><textarea value={managerNote} onChange={e=>setManagerNote(e.target.value)} placeholder="Required only for late-reported claims" /></div>
              </div>
              <div className="btn-row">
                <button className="btn" type="submit"><PlusCircle size={16} /> Register claim</button>
                <button className="btn secondary" type="button" onClick={()=>setTab('list')}>Cancel</button>
              </div>
              <div className="alert info" style={{marginTop:16}}>Registration is validated by backend rules (company access, role permission, policy in force, late-report note, TP-only policy restrictions). If you see <strong>403 Forbidden</strong>, confirm the logged-in user has a claim-registration role and belongs to the selected company.</div>
            </form>
          </div>
        )}

        {tab === 'actions' && (
          <div className="panel-body">
            <div className="form-grid">
              <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
              <div><label>Claim ID</label><input value={actId} onChange={e=>setActId(e.target.value)} placeholder="Claim ID" /></div>
              <div><label>Surveyor user ID</label><input value={surveyorId} onChange={e=>setSurveyorId(e.target.value)} placeholder="e.g. 4" /></div>
              <div style={{display:'flex',alignItems:'end'}}><button className="btn secondary" onClick={assign}><UserPlus size={16} /> Assign surveyor</button></div>

              <div><label>Move to stage</label><select value={toStage} onChange={e=>setToStage(e.target.value)}>{STAGES.map(s=><option key={s}>{s}</option>)}</select></div>
              <div><label>Reason (reject/cancel)</label><select value={reason} onChange={e=>setReason(e.target.value)}>{REASONS.map(r=><option key={r} value={r}>{r || '(none)'}</option>)}</select></div>
              <div className="span-2"><label>Note</label><input value={note} onChange={e=>setNote(e.target.value)} placeholder="Mandatory for rejection/cancellation" /></div>
            </div>
            <div className="btn-row">
              <button className="btn" onClick={transition}><ArrowRightLeft size={16} /> Move stage</button>
            </div>
            <div className="alert info" style={{marginTop:16}}>Stage rules are enforced by the backend. Surveyors can only see/act on assigned claims. Approval uses the Assessment tab (manager approval endpoint).</div>
          </div>
        )}

        {tab === 'assessment' && (
          <div className="panel-body">
            <div className="form-grid">
              <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
              <div><label>Claim ID</label><input value={assessClaimId} onChange={e=>setAssessClaimId(e.target.value)} placeholder="Claim ID" /></div>
              <div><label>Voluntary excess override</label><input value={volExcess} onChange={e=>setVolExcess(e.target.value)} /></div>
              <div style={{display:'flex',alignItems:'end'}}><label style={{display:'flex',gap:8,alignItems:'center',margin:0}}><input type="checkbox" checked={zeroDep} onChange={e=>setZeroDep(e.target.checked)} style={{width:'auto'}} /> Zero dep applied</label></div>
              <div className="span-4"><label>Assessment lines (JSON)</label><textarea rows={6} value={linesJson} onChange={e=>setLinesJson(e.target.value)} /></div>
            </div>
            <div className="btn-row">
              <button className="btn" onClick={createAssessment}><ClipboardCheck size={16} /> Create assessment</button>
              <button className="btn secondary" onClick={loadAssessment}>Load latest</button>
            </div>
            <div className="form-grid" style={{marginTop:18}}>
              <div className="span-2"><label>Approval note</label><input value={approvalNote} onChange={e=>setApprovalNote(e.target.value)} placeholder="Optional approval note" /></div>
              <div style={{display:'flex',alignItems:'end'}}><button className="btn" onClick={approve}><BadgeCheck size={16} /> Approve claim</button></div>
            </div>

            {assessment && (
              <div className="panel" style={{marginTop:20,marginBottom:0}}>
                <div className="panel-head"><div><h2>Assessment v{assessment.versionNo}</h2><p>Calculated by backend assessment rules.</p></div>{assessment.stopped ? <span className="badge red">STOPPED</span> : <span className="badge green">OK</span>}</div>
                <div className="panel-body">
                  <div className="detail-grid">
                    <div><div className="detail-label">Payable</div><div className="detail-value">? {Number(assessment.payable).toLocaleString('en-IN')}</div></div>
                    <div><div className="detail-label">Gross claimed</div><div className="detail-value">? {Number(assessment.grossClaimed).toLocaleString('en-IN')}</div></div>
                    <div><div className="detail-label">Admissible</div><div className="detail-value">? {Number(assessment.admissible).toLocaleString('en-IN')}</div></div>
                    <div><div className="detail-label">Compulsory / Voluntary excess</div><div className="detail-value">? {Number(assessment.compulsoryExcess).toLocaleString('en-IN')} / ? {Number(assessment.voluntaryExcess).toLocaleString('en-IN')}</div></div>
                    <div className="span-2"><div className="detail-label">Vehicle age</div><div className="detail-value">{assessment.vehicleAgeLabel}</div></div>
                  </div>
                  <div className="table-wrap" style={{marginTop:16}}>
                    <table className="data-table">
                      <thead><tr><th>#</th><th>Type</th><th>Part</th><th>Material</th><th>Claimed</th><th>Dep%</th><th>Admissible</th><th>Explanation</th></tr></thead>
                      <tbody>{(assessment.lines||[]).map((l:any)=>(<tr key={l.lineNo}><td>{l.lineNo}</td><td>{l.lineType}</td><td>{l.partName}</td><td>{l.material||'-'}</td><td>? {Number(l.claimed).toLocaleString('en-IN')}</td><td>{l.depPercent}</td><td>? {Number(l.admissible).toLocaleString('en-IN')}</td><td className="wrap">{l.explanation}</td></tr>))}</tbody>
                    </table>
                  </div>
                  <details style={{marginTop:16}}><summary style={{cursor:'pointer',color:'var(--brand)',fontWeight:600}}>View calculation explanation</summary><pre style={{whiteSpace:'pre-wrap',fontSize:12,background:'#f7f9fc',padding:14,borderRadius:10,marginTop:10,border:'1px solid #edf0f5'}}>{assessment.explanation}</pre></details>
                </div>
              </div>
            )}
          </div>
        )}
      </div>
    </>
  )
}
