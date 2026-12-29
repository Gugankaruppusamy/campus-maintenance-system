const user = Auth.requireRole(['ADMIN']);
document.getElementById('userName').textContent = user.name;
document.getElementById('userMeta').textContent = user.department || user.email;

function openModal(id){ document.getElementById(id).classList.remove('hidden'); }
function closeModal(id){ document.getElementById(id).classList.add('hidden'); }
document.querySelectorAll('[data-close]').forEach(b => b.addEventListener('click', () => closeModal(b.dataset.close)));
document.querySelectorAll('.modal-overlay').forEach(ov => ov.addEventListener('click', e => { if (e.target === ov) ov.classList.add('hidden'); }));

function escapeHtml(s){
  if (s === null || s === undefined) return '';
  return String(s).replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}

/* ---------- tab switching ---------- */
const tabs = ['overview', 'complaints', 'users', 'announcements'];
document.querySelectorAll('.nav-tab').forEach(link => {
  link.addEventListener('click', (e) => {
    e.preventDefault();
    const t = link.dataset.tab;
    tabs.forEach(x => document.getElementById('tab-' + x).classList.toggle('hidden', x !== t));
    document.querySelectorAll('.nav-tab').forEach(l => l.classList.toggle('active', l === link));
    if (t === 'overview') loadOverview();
    if (t === 'complaints') loadComplaintsTable();
    if (t === 'users') loadUsersTable();
    if (t === 'announcements') loadAnnouncements();
  });
});

/* ---------- overview ---------- */

async function loadOverview(){
  const stats = await api('/stats');
  const byStatus = stats.byStatus || {};
  const grid = document.getElementById('statGrid');
  grid.innerHTML = `
    <div class="stat-card accent"><div class="num">${stats.total || 0}</div><div class="label">Total Complaints</div></div>
    <div class="stat-card"><div class="num">${byStatus.PENDING || 0}</div><div class="label">Pending</div></div>
    <div class="stat-card"><div class="num">${byStatus.IN_PROGRESS || 0}</div><div class="label">In Progress</div></div>
    <div class="stat-card"><div class="num">${byStatus.RESOLVED || 0}</div><div class="label">Resolved</div></div>
    <div class="stat-card"><div class="num">${stats.avgResolutionHours != null ? stats.avgResolutionHours + 'h' : '—'}</div><div class="label">Avg. Resolution Time</div></div>
    <div class="stat-card"><div class="num">${stats.totalStudents || 0}</div><div class="label">Students</div></div>
    <div class="stat-card"><div class="num">${stats.totalStaff || 0}</div><div class="label">Maintenance Staff</div></div>
  `;

  renderBars('categoryBars', stats.byCategory || {}, 'var(--steel)');
  renderBars('statusBars', byStatus, 'var(--accent)');
}

function renderBars(containerId, data, color){
  const entries = Object.entries(data);
  const max = Math.max(1, ...entries.map(([,v]) => v));
  const el = document.getElementById(containerId);
  if (entries.length === 0) { el.innerHTML = '<p style="color:var(--ink-soft); font-size:13px;">No data yet.</p>'; return; }
  el.innerHTML = entries.map(([label, val]) => `
    <div style="margin-bottom:12px;">
      <div style="display:flex; justify-content:space-between; font-size:12.5px; margin-bottom:4px;">
        <span>${escapeHtml(statusLabel(label))}</span><span class="mono">${val}</span>
      </div>
      <div style="background:var(--paper); border-radius:6px; height:8px; overflow:hidden;">
        <div style="width:${(val/max*100).toFixed(0)}%; background:${color}; height:100%;"></div>
      </div>
    </div>
  `).join('');
}

/* ---------- complaints table ---------- */

async function loadComplaintsTable(){
  const params = new URLSearchParams();
  const status = document.getElementById('fStatus').value;
  const category = document.getElementById('fCategory').value;
  const priority = document.getElementById('fPriority').value;
  const search = document.getElementById('fSearch').value.trim();
  if (status) params.set('status', status);
  if (category) params.set('category', category);
  if (priority) params.set('priority', priority);
  if (search) params.set('search', search);

  const list = await api('/complaints?' + params.toString());
  const tbody = document.getElementById('complaintsTableBody');
  if (list.length === 0) {
    tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color:var(--ink-soft); padding:30px;">No complaints match these filters.</td></tr>`;
    return;
  }
  tbody.innerHTML = list.map(c => `
    <tr data-id="${c.complaintId}" style="cursor:pointer;">
      <td class="mono">${ticketId(c.complaintId)}</td>
      <td>${escapeHtml(c.studentName)}</td>
      <td>${escapeHtml(c.category)}</td>
      <td>${escapeHtml(c.locationBuilding)}${c.locationRoom ? ', ' + escapeHtml(c.locationRoom) : ''}</td>
      <td><span class="pill pill-${c.priority}">${c.priority}</span></td>
      <td><span class="badge badge-${c.status}">${statusLabel(c.status)}</span></td>
      <td>${c.assignedStaffName ? escapeHtml(c.assignedStaffName) : '<span style="color:var(--ink-soft);">Unassigned</span>'}</td>
      <td><button class="btn btn-outline btn-sm view-btn">View</button></td>
    </tr>
  `).join('');

  tbody.querySelectorAll('tr').forEach(row => {
    row.addEventListener('click', () => openComplaintDetail(parseInt(row.dataset.id)));
  });
}

document.getElementById('applyFilters').addEventListener('click', loadComplaintsTable);

document.getElementById('exportBtn').addEventListener('click', async (e) => {
  e.preventDefault();
  const res = await fetch('/api/complaints/export', { headers:{ 'X-Auth-Token': Auth.getToken() } });
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url; a.download = 'complaints_report.csv';
  document.body.appendChild(a); a.click(); a.remove();
  URL.revokeObjectURL(url);
});

let staffList = [];

async function openComplaintDetail(id){
  openModal('detailModal');
  document.getElementById('detailTitle').textContent = ticketId(id);
  document.getElementById('detailBody').innerHTML = '<p style="color:var(--ink-soft);">Loading…</p>';

  const [{ complaint, timeline }, staff] = await Promise.all([
    api(`/complaints/${id}`),
    staffList.length ? Promise.resolve(staffList) : api('/users?role=STAFF')
  ]);
  staffList = staff;
  const isFinal = complaint.status === 'RESOLVED' || complaint.status === 'CANCELLED';

  document.getElementById('detailBody').innerHTML = `
    <div style="display:flex; gap:10px; margin-bottom:14px; flex-wrap:wrap;">
      <span class="badge badge-${complaint.status}">${statusLabel(complaint.status)}</span>
      <span class="pill pill-${complaint.priority}">${complaint.priority} priority</span>
    </div>
    <p><b>Student:</b> ${escapeHtml(complaint.studentName)}</p>
    <p><b>Category:</b> ${escapeHtml(complaint.category)}</p>
    <p><b>Location:</b> ${escapeHtml(complaint.locationBuilding)} ${complaint.locationFloor ? '· ' + escapeHtml(complaint.locationFloor) : ''} ${complaint.locationRoom ? '· Room ' + escapeHtml(complaint.locationRoom) : ''}</p>
    <p>${escapeHtml(complaint.description)}</p>
    ${complaint.photoBefore ? `<img class="photo-thumb" src="/uploads/${complaint.photoBefore}">` : ''}
    ${complaint.photoAfter ? `<div><b>After:</b><img class="photo-thumb" src="/uploads/${complaint.photoAfter}"></div>` : ''}
    ${complaint.staffRemarks ? `<p><b>Staff remarks:</b> ${escapeHtml(complaint.staffRemarks)}</p>` : ''}

    <div class="field" style="margin-top:16px;">
      <label for="assignSelect">Assigned staff</label>
      <select id="assignSelect">
        <option value="">Unassigned</option>
        ${staffList.map(s => `<option value="${s.userId}" ${complaint.assignedStaffId === s.userId ? 'selected' : ''}>${escapeHtml(s.name)}</option>`).join('')}
      </select>
    </div>
    <button class="btn btn-dark btn-sm" id="assignBtn">Save Assignment</button>

    ${isFinal ? '' : `
      <div class="field" style="margin-top:18px;">
        <label for="statusSelect">Update status</label>
        <select id="statusSelect">
          <option value="ACCEPTED" ${complaint.status==='ACCEPTED'?'selected':''}>Accepted</option>
          <option value="IN_PROGRESS" ${complaint.status==='IN_PROGRESS'?'selected':''}>In Progress</option>
          <option value="RESOLVED">Resolved</option>
          <option value="CANNOT_RESOLVE">Cannot Resolve</option>
        </select>
      </div>
      <div class="field"><label for="remarksInput">Remarks</label><textarea id="remarksInput"></textarea></div>
      <button class="btn btn-primary btn-sm" id="updateStatusBtn">Save Status</button>
    `}
    <div id="detailActionMsg"></div>

    <h4 style="margin-top:20px; font-family:var(--font-body); text-transform:none; letter-spacing:0; font-size:14px;">Timeline</h4>
    <ul class="timeline">
      ${timeline.map(t => `
        <li>
          <div class="t-status">${statusLabel(t.newStatus)}</div>
          <div class="t-meta">${fmtDate(t.createdAt)}${t.actorName ? ' · ' + escapeHtml(t.actorName) : ''}</div>
          ${t.remarks ? `<div class="t-remarks">${escapeHtml(t.remarks)}</div>` : ''}
        </li>
      `).join('')}
    </ul>
  `;

  document.getElementById('assignBtn').addEventListener('click', async () => {
    const staffId = document.getElementById('assignSelect').value;
    const msg = document.getElementById('detailActionMsg');
    if (!staffId) { msg.innerHTML = `<div class="error-text">Choose a staff member first.</div>`; return; }
    try {
      await api(`/complaints/${id}/assign`, { method:'POST', body:{ staffId: parseInt(staffId) } });
      msg.innerHTML = `<div class="success-text">Assignment saved.</div>`;
      loadComplaintsTable();
    } catch (err) {
      msg.innerHTML = `<div class="error-text">${err.message}</div>`;
    }
  });

  const updateBtn = document.getElementById('updateStatusBtn');
  if (updateBtn) {
    updateBtn.addEventListener('click', async () => {
      const msg = document.getElementById('detailActionMsg');
      try {
        await api(`/complaints/${id}/status`, { method:'POST', body:{
          status: document.getElementById('statusSelect').value,
          remarks: document.getElementById('remarksInput').value.trim()
        }});
        closeModal('detailModal');
        loadComplaintsTable();
      } catch (err) {
        msg.innerHTML = `<div class="error-text">${err.message}</div>`;
      }
    });
  }
}

/* ---------- users ---------- */

let activeUserRole = 'STAFF';
document.querySelectorAll('#userRoleTabs button').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('#userRoleTabs button').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    activeUserRole = btn.dataset.r;
    loadUsersTable();
  });
});

async function loadUsersTable(){
  const list = await api('/users?role=' + activeUserRole);
  const tbody = document.getElementById('usersTableBody');
  if (list.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; color:var(--ink-soft); padding:30px;">No accounts here yet.</td></tr>`;
    return;
  }
  tbody.innerHTML = list.map(u => `
    <tr>
      <td>${escapeHtml(u.name)}</td>
      <td>${escapeHtml(u.email)}</td>
      <td>${escapeHtml(u.rollNo || u.department || '—')}${u.roomNo ? ' · ' + escapeHtml(u.roomNo) : ''}</td>
      <td><span class="badge ${u.status === 'ACTIVE' ? 'badge-RESOLVED' : 'badge-CANNOT_RESOLVE'}">${u.status}</span></td>
      <td>
        <button class="btn btn-outline btn-sm toggle-btn" data-id="${u.userId}" data-status="${u.status}">${u.status === 'ACTIVE' ? 'Block' : 'Unblock'}</button>
        <button class="btn btn-danger btn-sm delete-btn" data-id="${u.userId}">Delete</button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('.toggle-btn').forEach(b => b.addEventListener('click', async () => {
    const newStatus = b.dataset.status === 'ACTIVE' ? 'BLOCKED' : 'ACTIVE';
    await api(`/users/${b.dataset.id}`, { method:'PUT', body:{ status:newStatus } });
    loadUsersTable();
  }));
  tbody.querySelectorAll('.delete-btn').forEach(b => b.addEventListener('click', async () => {
    if (!confirm('Delete this account? This cannot be undone.')) return;
    try {
      await api(`/users/${b.dataset.id}`, { method:'DELETE' });
      loadUsersTable();
    } catch (err) { alert(err.message); }
  }));
}

document.getElementById('addStaffBtn').addEventListener('click', () => {
  document.getElementById('addStaffForm').reset();
  document.getElementById('addStaffError').innerHTML = '';
  openModal('addStaffModal');
});

document.getElementById('saveStaffBtn').addEventListener('click', async () => {
  const errorBox = document.getElementById('addStaffError');
  const btn = document.getElementById('saveStaffBtn');
  btn.disabled = true;
  try {
    await api('/users', { method:'POST', body:{
      name: document.getElementById('sName').value.trim(),
      email: document.getElementById('sEmail').value.trim(),
      role: document.getElementById('sRole').value,
      department: document.getElementById('sDept').value.trim(),
      phone: document.getElementById('sPhone').value.trim(),
      password: document.getElementById('sPassword').value
    }});
    closeModal('addStaffModal');
    staffList = []; // force refresh next time it's needed
    loadUsersTable();
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
  } finally {
    btn.disabled = false;
  }
});

/* ---------- announcements ---------- */

async function loadAnnouncements(){
  const list = await api('/announcements');
  const box = document.getElementById('announcementList');
  box.innerHTML = list.length === 0
    ? `<p style="color:var(--ink-soft); font-size:13px;">Nothing posted yet.</p>`
    : list.map(a => `
        <div class="announcement">
          <div class="a-title">${escapeHtml(a.title)}</div>
          <div>${escapeHtml(a.message)}</div>
          <div class="a-meta">${fmtDate(a.createdAt)}${a.author ? ' · ' + escapeHtml(a.author) : ''}</div>
        </div>
      `).join('');
}

document.getElementById('announcementForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const errorBox = document.getElementById('announcementError');
  try {
    await api('/announcements', { method:'POST', body:{
      title: document.getElementById('aTitle').value.trim(),
      message: document.getElementById('aMessage').value.trim()
    }});
    document.getElementById('announcementForm').reset();
    errorBox.innerHTML = '';
    loadAnnouncements();
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
  }
});

loadOverview();
