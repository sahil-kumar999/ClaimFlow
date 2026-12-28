const TOKEN_KEY = 'claimflow_token';
export function getToken() { return localStorage.getItem(TOKEN_KEY) || ''; }
export function setToken(t: string) { localStorage.setItem(TOKEN_KEY, t); }
export function clearToken() { localStorage.removeItem(TOKEN_KEY); }

const API_BASE = (import.meta as any).env?.VITE_API_BASE_URL || '';

export async function api(path: string, opts: RequestInit = {}) {
  const headers = new Headers(opts.headers || {});
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (!(opts.body instanceof FormData) && !headers.has('Content-Type') && opts.body) headers.set('Content-Type', 'application/json');
  const res = await fetch(`${API_BASE}${path}`, { ...opts, headers });
  const text = await res.text();
  let data: any = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!res.ok) {
    if (res.status === 401) { clearToken(); if (!location.pathname.includes('/login')) location.href = '/login'; }
    const msg = (data && (data.message || data.error || data.detail)) || (typeof data === 'string' ? data : '') || `Request failed (${res.status})`;
    throw new Error(`${res.status}: ${msg}`);
  }
  return data;
}

export function parseJwt(token: string): any {
  try { const base = token.split('.')[1]; return JSON.parse(atob(base.replace(/-/g, '+').replace(/_/g, '/'))); } catch { return null; }
}

export type Claim = { id:number; claimNumber:string; stage:string; policyId:number; branchId:number; dateOfLoss:string; reportedOn:string; registrationNumber:string; vehicleClass:string; assignedSurveyorId?:number; settlementMode:string; incidentNote?:string; companyId:number; financialYear:string; sequenceNumber:number }
export type Policy = { id:number; policyNumber:string; insuredName:string; registrationNumber:string; mobile?:string; coverType:string; startDate:string; endDate:string; branchId:number; idv:number }
export type ImportBatch = { id:number; status:string; totalRows:number; loadedCount:number; correctedCount:number; unchangedCount:number; leftOutCount:number; errorMessage?:string; fileName?:string }
export type ClaimDocument = { id:number; claimId:number; companyId:number; docType:string; detectedType:string; byteSize:number; storageKey:string; uploadedBy:number; uploadedAt:string }
export type DocumentRequirements = { claimType:string; required:string[]; present:string[]; missing:string[]; maxFileSizeBytes:number; allowedTypes:string[] }

export async function apiDownload(path: string) {
  const headers = new Headers();
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);
  const res = await fetch(`${API_BASE}${path}`, { headers });
  if (!res.ok) {
    if (res.status === 401) { clearToken(); if (!location.pathname.includes('/login')) location.href = '/login'; }
    const text = await res.text();
    let data: any = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    const msg = (data && (data.message || data.error || data.detail)) || (typeof data === 'string' ? data : '') || `Request failed (${res.status})`;
    throw new Error(`${res.status}: ${msg}`);
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.target = '_blank';
  a.rel = 'noopener';
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}
