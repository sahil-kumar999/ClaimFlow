import { useEffect, useState } from 'react'
import { api } from '../api'

type Claim = { id:number; claimNumber:string; stage:string; policyId:number; branchId:number; dateOfLoss:string; reportedOn:string; registrationNumber:string; vehicleClass:string; assignedSurveyorId?:number; settlementMode:string }
const STAGES = ['SURVEY_ASSIGNED','INSPECTED','ASSESSED','APPROVED','REJECTED','REPAIRED','SETTLED','CLOSED','CANCELLED']
const REASONS = ['','POLICY_NOT_IN_FORCE','NOT_COVERED','LATE_INTIMATION','FRAUD_SUSPECTED','INSUFFICIENT_DOCUMENTS','DUPLICATE_CLAIM','OTHER']

export default function Claims() {
  const [companyId, setCompanyId] = useState('1')
  const [claims, setClaims] = useState<Claim[]>([])
  const [err, setErr] = useState('')
  const [msg, setMsg] = useState('')
  // register form
  const [policyId, setPolicyId] = useState('')
  const [dateOfLoss, setDateOfLoss] = useState('')
  const [reportedOn, setReportedOn] = useState('')
  const [regNo, setRegNo] = useState('')
  const [vehicleClass, setVehicleClass] = useState('CAR')
  const [engineCc, setEngineCc] = useState('')
  const [incidentNote, setIncidentNote] = useState('Accident reported')
  const [managerNote, setManagerNote] = useState('')
  const [settlementMode, setSettlementMode] = useState('REIMBURSEMENT')
  // actions
  const [actId, setActId] = useState('')
  const [surveyorId, setSurveyorId] = useState('')
  const [toStage, setToStage] = useState('SURVEY_ASSIGNED')
  const [note, setNote] = useState('')
  const [reason, setReason] = useState('')
  // assessment
  const [assessClaimId, setAssessClaimId] = useState('')
  const [zeroDep, setZeroDep] = useState(false)
  const [volExcess, setVolExcess] = useState('0')
  const [linesJson, setLinesJson] = useState('[{"lineType":"PART","partName":"Front bumper","material":"PLASTIC","claimed":8500,"remarks":""},{"lineType":"LABOUR","partName":"Bumper fitment","claimed":1200}]')
  const [assessment, setAssessment] = useState<any>(null)
  const [approvalNote, setApprovalNote] = useState('')

  async function load() {
    setErr('')
    try { setClaims(await api(`/api/v1/claims?companyId=${companyId}&limit=100`)) }
    catch (e:any) { setErr(e.message) }
  }
  useEffect(() => { load() }, [])

  async function register(e: React.FormEvent) {
    e.preventDefault(); setErr(''); setMsg('')
    try {
      const body = { companyId: Number(companyId), policyId: Number(policyId), dateOfLoss, reportedOn, registrationNumber: regNo,
        vehicleClass, engineCc: engineCc? Number(engineCc): null, voluntaryExcess: 0, managerNote: managerNote || null, incidentNote, garageName: null, settlementMode }
      const c = await api('/api/v1/claims', { method:'POST', body: JSON.stringify(body) })
      setMsg(`Registered claim ${c.claimNumber} (id ${c.id})`)
      await load()
    } catch (e:any) { setErr(e.message) }
  }

  async function assign() {
    setErr(''); setMsg('')
    try { const c = await api(`/api/v1/claims/${actId}/assign-surveyor?companyId=${companyId}`, { method:'POST', body: JSON.stringify({ surveyorId: Number(surveyorId) }) }); setMsg(`Assigned surveyor on ${c.claimNumber}`); await load() }
    catch (e:any) { setErr(e.message) }
  }
  async function transition() {
    setErr(''); setMsg('')
    try { const c = await api(`/api/v1/claims/${actId}/transition?companyId=${companyId}`, { method:'POST', body: JSON.stringify({ toStage, reason: reason || null, note }) }); setMsg(`Moved ${c.claimNumber} to ${c.stage}`); await load() }
    catch (e:any) { setErr(e.message) }
  }

  async function createAssessment() {
    setErr(''); setMsg('')
    try {
      const lines = JSON.parse(linesJson)
      const body = { zeroDepApplied: zeroDep, voluntaryExcessOverride: volExcess === '' ? null : Number(volExcess), lines }
      const a = await api(`/api/v1/claims/${assessClaimId}/assessments?companyId=${companyId}`, { method:'POST', body: JSON.stringify(body) })
      setAssessment(a)
      setMsg(`Assessment v${a.versionNo} created. Payable ${a.payable}${a.stopped ? ' (STOPPED)' : ''}`)
      await load()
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

  return (
    <>
      <div className="card">
        <h2>Register claim</h2>
        <form onSubmit={register}>
          <div className="row">
            <div><label>Company ID</label><input value={companyId} onChange={e=>setCompanyId(e.target.value)} /></div>
            <div><label>Policy ID</label><input value={policyId} onChange={e=>setPolicyId(e.target.value)} placeholder="from policy search" /></div>
            <div><label>Date of loss</label><input type="date" value={dateOfLoss} onChange={e=>setDateOfLoss(e.target.value)} /></div>
            <div><label>Reported on</label><input type="date" value={reportedOn} onChange={e=>setReportedOn(e.target.value)} /></div>
            <div><label>Registration no.</label><input value={regNo} onChange={e=>setRegNo(e.target.value)} /></div>
            <div><label>Vehicle class</label><select value={vehicleClass} onChange={e=>setVehicleClass(e.target.value)}><option>CAR</option><option>TWO_WHEELER</option></select></div>
            <div><label>Engine CC (car)</label><input value={engineCc} onChange={e=>setEngineCc(e.target.value)} /></div>
            <div><label>Settlement mode</label><select value={settlementMode} onChange={e=>setSettlementMode(e.target.value)}><option>REIMBURSEMENT</option><option>CASHLESS</option></select></div>
          </div>
          <label>Incident note</label>
          <textarea value={incidentNote} onChange={e=>setIncidentNote(e.target.value)} />
          <label>Manager note (required if reported &gt; 7 days late)</label>
          <textarea value={managerNote} onChange={e=>setManagerNote(e.target.value)} />
          <div><button type="submit">Register</button> <button type="button" className="secondary" onClick={load}>Refresh list</button></div>
        </form>
        {msg && <div className="ok">{msg}</div>}
        {err && <div className="error">{err}</div>}
      </div>

      <div className="card">
        <h2>Claim actions</h2>
        <div className="row">
          <div><label>Claim ID</label><input value={actId} onChange={e=>setActId(e.target.value)} /></div>
          <div><label>Surveyor user ID (for assign)</label><input value={surveyorId} onChange={e=>setSurveyorId(e.target.value)} />
            <button type="button" onClick={assign}>Assign surveyor</button></div>
          <div><label>Move to stage</label><select value={toStage} onChange={e=>setToStage(e.target.value)}>{STAGES.map(s=><option key={s}>{s}</option>)}</select>
            <label>Reason (required for REJECTED/CANCELLED)</label>
            <select value={reason} onChange={e=>setReason(e.target.value)}>{REASONS.map(r=><option key={r} value={r}>{r || '(none)'}</option>)}</select>
            <label>Note (mandatory for reject/cancel)</label><input value={note} onChange={e=>setNote(e.target.value)} />
            <button type="button" onClick={transition}>Move stage</button></div>
        </div>
        <p className="small">Stage rules enforced by backend. A surveyor can see only assigned claims. Late reports (&gt;7 days) need manager note. Rejection needs a fixed reason + note; cancellation needs reason + note. Use Approve section for approval (limits/self-approval checks).</p>
      </div>

      <div className="card">
        <h2>Assessment &amp; approval</h2>
        <div className="row">
          <div><label>Claim ID</label><input value={assessClaimId} onChange={e=>setAssessClaimId(e.target.value)} /></div>
          <div><label>Voluntary excess override</label><input value={volExcess} onChange={e=>setVolExcess(e.target.value)} /></div>
          <div style={{display:'flex',alignItems:'center',gap:8}}><label><input type="checkbox" checked={zeroDep} onChange={e=>setZeroDep(e.target.checked)} /> Zero dep applied</label></div>
        </div>
        <label>Lines (JSON array: lineType PART/LABOUR/PAINTING, partName, material for PART, claimed, optional paintMaterial/paintLabour/remarks)</label>
        <textarea rows={5} value={linesJson} onChange={e=>setLinesJson(e.target.value)} />
        <div>
          <button type="button" onClick={createAssessment}>Create assessment</button>
          <button type="button" className="secondary" onClick={loadAssessment}>Load latest</button>
        </div>
        <div style={{marginTop:10}}>
          <label>Approval note</label>
          <input value={approvalNote} onChange={e=>setApprovalNote(e.target.value)} />
          <button type="button" onClick={approve}>Approve (manager)</button>
        </div>
        {assessment && (
          <div style={{marginTop:12}}>
            <p><b>Assessment v{assessment.versionNo}</b> | payable: {assessment.payable} | gross: {assessment.grossClaimed} | admissible: {assessment.admissible} | stopped: {String(assessment.stopped)} | repairOver75: {String(assessment.repairOver75)} | payableOverIdv: {String(assessment.payableOverIdv)}</p>
            <p className="small">Compulsory excess: {assessment.compulsoryExcess} | Voluntary: {assessment.voluntaryExcess} | Age: {assessment.vehicleAgeLabel}</p>
            <table>
              <thead><tr><th>#</th><th>Type</th><th>Part</th><th>Material</th><th>Claimed</th><th>Dep%</th><th>Admissible</th><th>Explanation</th></tr></thead>
              <tbody>{(assessment.lines||[]).map((l:any)=>(<tr key={l.lineNo}><td>{l.lineNo}</td><td>{l.lineType}</td><td>{l.partName}</td><td>{l.material||''}</td><td>{l.claimed}</td><td>{l.depPercent}</td><td>{l.admissible}</td><td>{l.explanation}</td></tr>))}</tbody>
            </table>
            <pre style={{whiteSpace:'pre-wrap', fontSize:12, background:'#f7f7f7', padding:10, marginTop:10}}>{assessment.explanation}</pre>
          </div>
        )}
      </div>

      <div className="card">
        <h2>Claims</h2>
        <table>
          <thead><tr><th>ID</th><th>Claim #</th><th>Stage</th><th>Policy</th><th>Reg No</th><th>Loss</th><th>Reported</th><th>Surveyor</th></tr></thead>
          <tbody>
            {claims.map(c => <tr key={c.id}><td>{c.id}</td><td>{c.claimNumber}</td><td>{c.stage}</td><td>{c.policyId}</td><td>{c.registrationNumber}</td><td>{c.dateOfLoss}</td><td>{c.reportedOn}</td><td>{c.assignedSurveyorId ?? ''}</td></tr>)}
            {claims.length===0 && <tr><td colSpan={8} className="small">No claims.</td></tr>}
          </tbody>
        </table>
      </div>
    </>
  )
}
