/* Shared API client + small helpers used across every page. */

const API_BASE = '/api';

const Auth = {
  getToken(){ return localStorage.getItem('cms_token'); },
  getUser(){
    const raw = localStorage.getItem('cms_user');
    return raw ? JSON.parse(raw) : null;
  },
  setSession(token, user){
    localStorage.setItem('cms_token', token);
    localStorage.setItem('cms_user', JSON.stringify(user));
  },
  clear(){
    localStorage.removeItem('cms_token');
    localStorage.removeItem('cms_user');
  },
  requireRole(roles){
    const user = Auth.getUser();
    const token = Auth.getToken();
    if (!token || !user || !roles.includes(user.role)) {
      window.location.href = '/index.html';
      return null;
    }
    return user;
  }
};

async function api(path, { method = 'GET', body = null } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  const token = Auth.getToken();
  if (token) headers['X-Auth-Token'] = token;

  const res = await fetch(API_BASE + path, {
    method,
    headers,
    body: body ? JSON.stringify(body) : null
  });

  let json;
  try { json = await res.json(); } catch (e) { json = { success:false, message:'Unexpected server response' }; }

  if (res.status === 401) {
    Auth.clear();
    window.location.href = '/index.html';
    throw new Error('Session expired');
  }
  if (!json.success) {
    throw new Error(json.message || 'Something went wrong');
  }
  return json.data;
}

function logout(){
  api('/logout', { method:'POST' }).catch(()=>{}).finally(() => {
    Auth.clear();
    window.location.href = '/index.html';
  });
}

/* ---------- small formatting helpers reused by every dashboard ---------- */

function fmtDate(sqlTimestamp){
  if (!sqlTimestamp) return '—';
  const d = new Date(sqlTimestamp.replace(' ', 'T'));
  if (isNaN(d.getTime())) return sqlTimestamp;
  return d.toLocaleString(undefined, { day:'2-digit', month:'short', year:'numeric', hour:'2-digit', minute:'2-digit' });
}

function statusLabel(s){
  return (s || '').replace(/_/g, ' ');
}

function ticketId(id){
  return 'WO-' + String(id).padStart(4, '0');
}

function fileToDataUrl(file){
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = reject;
    reader.readAsDataURL(file);
  });
}

function el(html){
  const t = document.createElement('template');
  t.innerHTML = html.trim();
  return t.content.firstElementChild;
}
