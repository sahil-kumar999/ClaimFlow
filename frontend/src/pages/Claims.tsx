import { useEffect, useMemo, useState } from 'react'
import { PlusCircle, RefreshCw, Search, UserPlus, ArrowRightLeft, ClipboardCheck, BadgeCheck, AlertTriangle, FileText, UploadCloud, Eye, Paperclip } from 'lucide-react'
import { api, apiDownload, type Claim, type ClaimDocument, type DocumentRequirements } from '../api'

const STAGES = ['SURVEY_ASSIGNED','INSPECTED','ASSESSED','APPROVED','REJECTED','REPAIRED','SETTLED','CLOSED','CANCELLED']
const REASONS = ['','POLICY_NOT_IN_FORCE','NOT_COVERED','LATE_INTIMATION','FRAUD_SUSPECTED','INSUFFICIENT_DOCUMENTS','DUPLICATE_CLAIM','OTHER']
const DOC_TYPES = ['DRIVING_LICENCE','REGISTRATION_CERTIFICATE','DAMAGE_PHOTO','GARAGE_BILL']
const DOC_LABELS: Record<string,string> = { DRIVING_LICENCE:'Driving licence', REGISTRATION_CERTIFICATE:'Registration certificate', DAMAGE_PHOTO:'Accident / damage photo', GARAGE_BILL:'Repair bill / invoice' }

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
  const [tab, setTab] = useState<'list'|'register'|'actions'|'assessment'|'documents'>('list')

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

  const [docClaimId, setDocClaimId] = useState('')
  const [docType, setDocType] = useState('DAMAGE_PHOTO')
  const [docFile, setDocFile] = useState<File | null>(null)
  const [documents, setDocuments] = useState<ClaimDocument[]>([])
  const [requirements, setRequirements] = useState<DocumentRequirements | null>(null)
  const [docBusy, setDocBusy] = useState(false)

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
  async function loadDocuments(id = docClaimId) {
    if (!id.trim()) { setErr('Enter a claim ID first'); return }
    setErr(''); setDocBusy(true)
    try {
      const [docs, req] = await Promise.all([
        api(`/api/v1/claims/${id}/documents?companyId=${companyId}`),
        api(`/api/v1/claims/${id}/documents/missing?companyId=${companyId}`)
      ])
      setDocuments(docs); setRequirements(req)
    } catch (e:any) { setErr(e.message) }
    finally { setDocBusy(false) }
  }
  async function uploadDocument(e: React.FormEvent) {
    e.preventDefault(); setErr(''); setMsg('')
    if (!docClaimId.trim()) { setErr('Enter a claim ID first'); return }
    if (!docFile) { setErr('Choose a JPG, PNG or PDF file first'); return }
    setDocBusy(true)
    try {
      const fd = new FormData()
      fd.append('file', docFile)
      const saved = await api(`/api/v1/claims/${docClaimId}/documents?companyId=${companyId}&docType=${docType}`, { method:'POST', body: fd })
      setMsg(`Uploaded ${DOC_LABELS[saved.docType] || saved.docType} — ${saved.detectedType}, ${Math.round(saved.byteSize/1024)} KB`)
      setDocFile(null)
      await loadDocuments()
    } catch (err:any) { setErr(err.message) }
    finally { setDocBusy(false) }
  }
  async function viewDocument(docId: number) {
    setErr('')
    try { await apiDownload(`/api/v1/claims/${docClaimId}/documents/${docId}/download?companyId=${companyId}`) }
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
            {(['list','register','actions','assessment','documents'] as const).map(t => (
              <button key={t} className={`btn ${tab===t?'':'secondary'}`} onClick={()=>{setTab(t); if(t==='documents' && docClaimId) loadDocuments()}}>{t==='list'?'Claims list':t==='register'?'Register claim':t==='actions'?'Claim actions':t==='assessment'?'Assessment':'Documents'}</button>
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
                      <td><div className="btn-row" style={{marginTop:0,gap:6}}>
                        <button className="btn secondary" style={{padding:'6px 10px',fontSize:12}} onClick={()=>{setActId(String(c.id)); setAssessClaimId(String(c.id)); setTab('actions')}}>Manage</button>
                        <button className="btn secondary" style={{padding:'6px 10px',fontSize:12}} onClick={()=>{setDocClaimId(String(c.id)); setTab('documents'); loadDocuments(String(c.id))}}><Paperclip size={13} /> Docs</button>
                      </div></td>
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

        {tab === 'documents' && (
          <div className="panel-body">
            <div className="form-grid">
              <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
              <div><label>Claim ID *</label><input value={docClaimId} onChange={e=>setDocClaimId(e.target.value)} placeholder="Claim ID" /></div>
              <div style={{display:'flex',alignItems:'end'}}><button className="btn secondary" onClick={()=>loadDocuments()} disabled={docBusy}><FileText size={16} /> Load documents</button></div>
            </div>

            {requirements && (
              <div className="alert info" style={{marginTop:16}}>
                <div style={{fontWeight:600,marginBottom:8}}>Required documents for {requirements.claimType} claim</div>
                <div className="btn-row" style={{marginTop:0,gap:8}}>
                  {requirements.required.map(d => (
                    <span key={d} className={`badge ${requirements.present.includes(d) ? 'green' : 'amber'}`}>
                      {requirements.present.includes(d) ? '✓ ' : '• '}{DOC_LABELS[d] || d}
                    </span>
                  ))}
                </div>
                <div className="small" style={{marginTop:8}}>
                  Allowed: JPG, PNG, PDF (damage photos must be JPG/PNG). Max {Math.round(requirements.maxFileSizeBytes/1024/1024)} MB.
                  Content is verified on the server; renamed or oversized files are rejected.
                </div>
              </div>
            )}

            <form onSubmit={uploadDocument} style={{marginTop:18}}>
              <div className="form-grid">
                <div><label>Document type *</label><select value={docType} onChange={e=>setDocType(e.target.value)}>{DOC_TYPES.map(d=><option key={d} value={d}>{DOC_LABELS[d]}</option>)}</select></div>
                <div className="span-3"><label>File (JPG / PNG / PDF) *</label>
                  <div className="upload-box">
                    <input type="file" accept=".jpg,.jpeg,.png,.pdf" onChange={e=>setDocFile(e.target.files?.[0]||null)} />
                    <div className="file-name">{docFile ? <>Selected: <strong>{docFile.name}</strong> ({Math.round(docFile.size/1024)} KB)</> : 'Choose an accident photo, repair bill or PDF document.'}</div>
                  </div>
                </div>
              </div>
              <div className="btn-row">
                <button className="btn" type="submit" disabled={docBusy || !docClaimId.trim()}><UploadCloud size={16} /> {docBusy ? 'Working...' : 'Upload document'}</button>
              </div>
            </form>

            <div className="table-wrap" style={{marginTop:20}}>
              <table className="data-table">
                <thead><tr><th>ID</th><th>Document type</th><th>Detected content</th><th>Size</th><th>Uploaded at</th><th>File</th></tr></thead>
                <tbody>
                  {documents.map(d => (
                    <tr key={d.id}>
                      <td>{d.id}</td>
                      <td style={{fontWeight:600}}>{DOC_LABELS[d.docType] || d.docType}</td>
                      <td>{d.detectedType}</td>
                      <td>{Math.round(d.byteSize/1024)} KB</td>
                      <td>{d.uploadedAt?.replace('T',' ').slice(0,19)}</td>
                      <td><button className="btn secondary" style={{padding:'6px 10px',fontSize:12}} onClick={()=>viewDocument(d.id)}><Eye size={13} /> View</button></td>
                    </tr>
                  ))}
                  {!docBusy && documents.length===0 && <tr><td colSpan={6}><div className="empty">No documents uploaded for this claim yet.</div></td></tr>}
                </tbody>
              </table>
            </div>
            <div className="alert info" style={{marginTop:16}}>Server-side validation checks maximum size, allowed extensions and real file content (magic bytes). Required documents are enforced by claim type before approval.</div>
          </div>
        )}
      </div>
    </>
  )
}
