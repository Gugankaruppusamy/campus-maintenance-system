const user = Auth.requireRole(['STAFF']);
let allComplaints = [];
let activeFilter = 'ALL';

document.getElementById('userName').textContent = user.name;
document.getElementById('userMeta').textContent = user.department || user.email;

function openModal(id){ document.getElementById(id).classList.remove('hidden'); }
function closeModal(id){ document.getElementById(id).classList.add('hidden'); }
document.querySelectorAll('[data-close]').forEach(b => b.addEventListener('click', () => closeModal(b.dataset.close)));
document.querySelectorAll('.modal-overlay').forEach(ov => ov.addEventListener('click', e => { if (e.target === ov) ov.classList.add('hidden'); }));

async function loadComplaints(){
  allComplaints = await api('/complaints');
  renderComplaints();
}

function renderComplaints(){
  const list = document.getElementById('complaintList');
  const filtered = activeFilter === 'ALL' ? allComplaints : allComplaints.filter(c => c.status === activeFilter);

  if (filtered.length === 0) {
    list.innerHTML = `<div class="empty-state card"><h4>Nothing here</h4><p>No work orders in this category right now.</p></div>`;
    return;
  }

  list.innerHTML = filtered.map(c => `
    <div class="tag-card" data-id="${c.complaintId}">
      <div class="tag-head">
        <span class="tag-id">${ticketId(c.complaintId)}</span>
        <span class="badge badge-${c.status}">${statusLabel(c.status)}</span>
      </div>
      <div class="tag-body">
        <h4>${escapeHtml(c.category)} — ${escapeHtml(c.locationBuilding)}${c.locationRoom ? ', Room ' + escapeHtml(c.locationRoom) : ''}</h4>
        <p style="margin:0; font-size:13.5px; color:var(--ink-soft);">${escapeHtml(truncate(c.description, 120))}</p>
        <div class="tag-meta">
          <span class="pill pill-${c.priority}">${c.priority}</span>
          <span>🎓 ${escapeHtml(c.studentName)}</span>
          <span>🗓 ${fmtDate(c.createdAt)}</span>
        </div>
      </div>
    </div>
  `).join('');

  list.querySelectorAll('.tag-card').forEach(card => {
    card.addEventListener('click', () => openDetail(parseInt(card.dataset.id)));
  });
}

document.querySelectorAll('#filterTabs button').forEach(btn => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('#filterTabs button').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    activeFilter = btn.dataset.f;
    renderComplaints();
  });
});

async function openDetail(id){
  openModal('detailModal');
  document.getElementById('detailTitle').textContent = ticketId(id);
  document.getElementById('detailBody').innerHTML = '<p style="color:var(--ink-soft);">Loading…</p>';

  const { complaint, timeline } = await api(`/complaints/${id}`);
  const isFinal = complaint.status === 'RESOLVED' || complaint.status === 'CANNOT_RESOLVE';

  document.getElementById('detailBody').innerHTML = `
    <div style="display:flex; gap:10px; margin-bottom:14px; flex-wrap:wrap;">
      <span class="badge badge-${complaint.status}">${statusLabel(complaint.status)}</span>
      <span class="pill pill-${complaint.priority}">${complaint.priority} priority</span>
    </div>
    <h4 style="font-family:var(--font-body); text-transform:none; letter-spacing:0;">${escapeHtml(complaint.category)}</h4>
    <p><b>Reported by:</b> ${escapeHtml(complaint.studentName)}</p>
    <p><b>Location:</b> ${escapeHtml(complaint.locationBuilding)} ${complaint.locationFloor ? '· ' + escapeHtml(complaint.locationFloor) : ''} ${complaint.locationRoom ? '· Room ' + escapeHtml(complaint.locationRoom) : ''}</p>
    <p>${escapeHtml(complaint.description)}</p>
    ${complaint.photoBefore ? `<img class="photo-thumb" src="/uploads/${complaint.photoBefore}" alt="Photo of the damage">` : ''}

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

    ${isFinal ? '' : `
      <h4 style="margin-top:20px; font-family:var(--font-body); text-transform:none; letter-spacing:0; font-size:14px;">Update Status</h4>
      <div class="field">
        <label for="statusSelect">New status</label>
        <select id="statusSelect">
          ${complaint.status === 'ACCEPTED' ? '<option value="ACCEPTED">Accepted</option>' : ''}
          <option value="IN_PROGRESS" ${complaint.status==='IN_PROGRESS'?'selected':''}>In Progress</option>
          <option value="RESOLVED">Resolved</option>
          <option value="CANNOT_RESOLVE">Cannot Resolve</option>
        </select>
      </div>
      <div class="field">
        <label for="remarksInput">Remarks</label>
        <textarea id="remarksInput" placeholder="What did you find / fix?"></textarea>
      </div>
      <div class="field">
        <label for="afterPhoto">After photo (optional, recommended when resolving)</label>
        <input type="file" id="afterPhoto" accept="image/*">
      </div>
      <div id="updateError"></div>
      <button class="btn btn-primary" id="updateStatusBtn">Save Update</button>
    `}
  `;

  const updateBtn = document.getElementById('updateStatusBtn');
  if (updateBtn) {
    updateBtn.addEventListener('click', async () => {
      const errorBox = document.getElementById('updateError');
      updateBtn.disabled = true; updateBtn.textContent = 'Saving…';
      try {
        const body = {
          status: document.getElementById('statusSelect').value,
          remarks: document.getElementById('remarksInput').value.trim()
        };
        const fileInput = document.getElementById('afterPhoto');
        if (fileInput.files[0]) {
          body.photoAfterBase64 = await fileToDataUrl(fileInput.files[0]);
        }
        await api(`/complaints/${id}/status`, { method:'POST', body });
        closeModal('detailModal');
        await loadComplaints();
      } catch (err) {
        errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
        updateBtn.disabled = false; updateBtn.textContent = 'Save Update';
      }
    });
  }
}

/* ---------- profile ---------- */

document.getElementById('profileLink').addEventListener('click', (e) => {
  e.preventDefault();
  document.getElementById('pName').value = user.name || '';
  document.getElementById('pDept').value = user.department || '';
  document.getElementById('pPhone').value = user.phone || '';
  document.getElementById('profileError').innerHTML = '';
  openModal('profileModal');
});

document.getElementById('saveProfileBtn').addEventListener('click', async () => {
  const errorBox = document.getElementById('profileError');
  const btn = document.getElementById('saveProfileBtn');
  btn.disabled = true;
  try {
    const updated = await api('/me', { method:'PUT', body:{
      name: document.getElementById('pName').value.trim(),
      department: document.getElementById('pDept').value.trim(),
      roomNo: '',
      phone: document.getElementById('pPhone').value.trim()
    }});
    Auth.setSession(Auth.getToken(), updated);
    document.getElementById('userName').textContent = updated.name;
    closeModal('profileModal');
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
  } finally {
    btn.disabled = false;
  }
});

function escapeHtml(s){
  if (s === null || s === undefined) return '';
  return String(s).replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}
function truncate(s, n){ return (s && s.length > n) ? s.slice(0, n) + '…' : (s || ''); }

loadComplaints();
