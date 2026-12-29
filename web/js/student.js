const user = Auth.requireRole(['STUDENT']);
let allComplaints = [];
let activeFilter = 'ALL';

document.getElementById('userName').textContent = user.name;
document.getElementById('userMeta').textContent = user.rollNo || user.email;

function openModal(id){ document.getElementById(id).classList.remove('hidden'); }
function closeModal(id){ document.getElementById(id).classList.add('hidden'); }
document.querySelectorAll('[data-close]').forEach(b => b.addEventListener('click', () => closeModal(b.dataset.close)));
document.querySelectorAll('.modal-overlay').forEach(ov => ov.addEventListener('click', e => { if (e.target === ov) ov.classList.add('hidden'); }));

/* ---------- load + render complaints ---------- */

async function loadComplaints(){
  allComplaints = await api('/complaints');
  renderComplaints();
}

function renderComplaints(){
  const list = document.getElementById('complaintList');
  const filtered = activeFilter === 'ALL' ? allComplaints : allComplaints.filter(c => c.status === activeFilter);

  if (filtered.length === 0) {
    list.innerHTML = `<div class="empty-state card"><h4>No complaints here</h4><p>Nothing in this category yet.</p></div>`;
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
          <span>🗓 ${fmtDate(c.createdAt)}</span>
          ${c.assignedStaffName ? `<span>🔧 ${escapeHtml(c.assignedStaffName)}</span>` : ''}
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

/* ---------- new complaint ---------- */

document.getElementById('newComplaintBtn').addEventListener('click', () => {
  document.getElementById('newComplaintForm').reset();
  document.getElementById('newComplaintError').innerHTML = '';
  openModal('newComplaintModal');
});

document.getElementById('submitComplaintBtn').addEventListener('click', async () => {
  const errorBox = document.getElementById('newComplaintError');
  errorBox.innerHTML = '';
  const category = document.getElementById('category').value;
  const locationBuilding = document.getElementById('locationBuilding').value.trim();
  const description = document.getElementById('description').value.trim();
  if (!category || !locationBuilding || !description) {
    errorBox.innerHTML = `<div class="error-text">Category, building and description are required.</div>`;
    return;
  }

  const btn = document.getElementById('submitComplaintBtn');
  btn.disabled = true; btn.textContent = 'Submitting…';

  try {
    const body = {
      category,
      locationBuilding,
      locationFloor: document.getElementById('locationFloor').value.trim(),
      locationRoom: document.getElementById('locationRoom').value.trim(),
      description,
      priority: document.getElementById('priority').value
    };
    const fileInput = document.getElementById('photo');
    if (fileInput.files[0]) {
      body.photoBase64 = await fileToDataUrl(fileInput.files[0]);
    }
    await api('/complaints', { method:'POST', body });
    closeModal('newComplaintModal');
    await loadComplaints();
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
  } finally {
    btn.disabled = false; btn.textContent = 'Submit Complaint';
  }
});

/* ---------- complaint detail ---------- */

async function openDetail(id){
  openModal('detailModal');
  document.getElementById('detailTitle').textContent = ticketId(id);
  document.getElementById('detailBody').innerHTML = '<p style="color:var(--ink-soft);">Loading…</p>';
  document.getElementById('detailFoot').innerHTML = '';

  const { complaint, timeline } = await api(`/complaints/${id}`);

  document.getElementById('detailBody').innerHTML = `
    <div style="display:flex; gap:10px; margin-bottom:14px; flex-wrap:wrap;">
      <span class="badge badge-${complaint.status}">${statusLabel(complaint.status)}</span>
      <span class="pill pill-${complaint.priority}">${complaint.priority} priority</span>
    </div>
    <h4 style="font-family:var(--font-body); text-transform:none; letter-spacing:0;">${escapeHtml(complaint.category)}</h4>
    <p><b>Location:</b> ${escapeHtml(complaint.locationBuilding)} ${complaint.locationFloor ? '· ' + escapeHtml(complaint.locationFloor) : ''} ${complaint.locationRoom ? '· Room ' + escapeHtml(complaint.locationRoom) : ''}</p>
    <p>${escapeHtml(complaint.description)}</p>
    ${complaint.photoBefore ? `<img class="photo-thumb" src="/uploads/${complaint.photoBefore}" alt="Photo of the damage">` : ''}
    ${complaint.assignedStaffName ? `<p style="margin-top:10px;"><b>Assigned to:</b> ${escapeHtml(complaint.assignedStaffName)}</p>` : ''}
    ${complaint.staffRemarks ? `<p><b>Staff remarks:</b> ${escapeHtml(complaint.staffRemarks)}</p>` : ''}
    ${complaint.photoAfter ? `<div><b>After photo:</b><img class="photo-thumb" src="/uploads/${complaint.photoAfter}" alt="Photo after fix"></div>` : ''}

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

    ${complaint.status === 'RESOLVED' ? `
      <h4 style="margin-top:20px; font-family:var(--font-body); text-transform:none; letter-spacing:0; font-size:14px;">Rate this fix</h4>
      <div id="feedbackArea">
        <div class="field">
          <select id="ratingSelect">
            <option value="5">★★★★★ Excellent</option>
            <option value="4">★★★★ Good</option>
            <option value="3">★★★ Okay</option>
            <option value="2">★★ Poor</option>
            <option value="1">★ Very poor</option>
          </select>
        </div>
        <div class="field"><textarea id="feedbackComments" placeholder="Any comments? (optional)"></textarea></div>
        <button class="btn btn-primary btn-sm" id="submitFeedbackBtn">Submit Feedback</button>
        <div id="feedbackMsg"></div>
      </div>
    ` : ''}
  `;

  const footBtns = [];
  if (complaint.status === 'PENDING') {
    footBtns.push(`<button class="btn btn-danger" id="cancelComplaintBtn">Cancel Complaint</button>`);
  }
  document.getElementById('detailFoot').innerHTML = footBtns.join('');

  const cancelBtn = document.getElementById('cancelComplaintBtn');
  if (cancelBtn) {
    cancelBtn.addEventListener('click', async () => {
      if (!confirm('Cancel this complaint?')) return;
      cancelBtn.disabled = true;
      try {
        await api(`/complaints/${id}/cancel`, { method:'POST' });
        closeModal('detailModal');
        await loadComplaints();
      } catch (err) {
        alert(err.message);
        cancelBtn.disabled = false;
      }
    });
  }

  const feedbackBtn = document.getElementById('submitFeedbackBtn');
  if (feedbackBtn) {
    feedbackBtn.addEventListener('click', async () => {
      feedbackBtn.disabled = true;
      try {
        const rating = parseInt(document.getElementById('ratingSelect').value);
        const comments = document.getElementById('feedbackComments').value.trim();
        await api(`/complaints/${id}/feedback`, { method:'POST', body:{ rating, comments } });
        document.getElementById('feedbackArea').innerHTML = `<div class="success-text">Thanks — your feedback was recorded.</div>`;
      } catch (err) {
        document.getElementById('feedbackMsg').innerHTML = `<div class="error-text">${err.message}</div>`;
        feedbackBtn.disabled = false;
      }
    });
  }
}

/* ---------- profile ---------- */

document.getElementById('profileLink').addEventListener('click', (e) => {
  e.preventDefault();
  document.getElementById('pName').value = user.name || '';
  document.getElementById('pDept').value = user.department || '';
  document.getElementById('pRoom').value = user.roomNo || '';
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
      roomNo: document.getElementById('pRoom').value.trim(),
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

/* ---------- announcements ---------- */

async function loadAnnouncements(){
  const list = await api('/announcements');
  const box = document.getElementById('announcementList');
  if (list.length === 0) {
    box.innerHTML = `<p style="color:var(--ink-soft); font-size:13px; margin:0;">No announcements right now.</p>`;
    return;
  }
  box.innerHTML = list.map(a => `
    <div class="announcement">
      <div class="a-title">${escapeHtml(a.title)}</div>
      <div>${escapeHtml(a.message)}</div>
      <div class="a-meta">${fmtDate(a.createdAt)}${a.author ? ' · ' + escapeHtml(a.author) : ''}</div>
    </div>
  `).join('');
}

/* ---------- notifications ---------- */

document.getElementById('notifBell').addEventListener('click', (e) => {
  e.stopPropagation();
  const panel = document.getElementById('notifPanel');
  const opening = panel.classList.contains('hidden');
  panel.classList.toggle('hidden');
  if (opening) loadNotifications();
});
document.addEventListener('click', (e) => {
  const panel = document.getElementById('notifPanel');
  if (!panel.classList.contains('hidden') && !panel.contains(e.target) && e.target.id !== 'notifBell') {
    panel.classList.add('hidden');
  }
});

document.getElementById('markAllReadBtn').addEventListener('click', async (e) => {
  e.stopPropagation();
  await api('/notifications/read-all', { method:'POST' });
  loadNotifications();
});

function relativeTime(sqlTimestamp){
  const d = new Date(sqlTimestamp.replace(' ', 'T'));
  const diffMs = Date.now() - d.getTime();
  const mins = Math.round(diffMs / 60000);
  if (mins < 1) return 'just now';
  if (mins < 60) return mins + 'm ago';
  const hrs = Math.round(mins / 60);
  if (hrs < 24) return hrs + 'h ago';
  return Math.round(hrs / 24) + 'd ago';
}

async function loadNotifications(){
  const { notifications, unreadCount } = await api('/notifications');
  const badge = document.getElementById('notifBadge');
  if (unreadCount > 0) {
    badge.textContent = unreadCount > 9 ? '9+' : unreadCount;
    badge.classList.remove('hidden');
  } else {
    badge.classList.add('hidden');
  }

  const list = document.getElementById('notifList');
  if (notifications.length === 0) {
    list.innerHTML = `<div class="notif-empty">No notifications yet.<br>You'll be notified here when a complaint you raised is resolved.</div>`;
    return;
  }
  list.innerHTML = notifications.map(n => `
    <div class="notif-item ${n.isRead ? '' : 'unread'}" data-id="${n.id}" data-complaint="${n.complaintId ?? ''}">
      <div class="n-msg">${escapeHtml(n.message)}</div>
      <div class="n-time">${relativeTime(n.createdAt)}</div>
    </div>
  `).join('');

  list.querySelectorAll('.notif-item').forEach(item => {
    item.addEventListener('click', async () => {
      const id = item.dataset.id;
      const complaintId = item.dataset.complaint;
      await api(`/notifications/${id}/read`, { method:'POST' });
      document.getElementById('notifPanel').classList.add('hidden');
      loadNotifications();
      if (complaintId) openDetail(parseInt(complaintId));
    });
  });
}

loadNotifications();
setInterval(loadNotifications, 15000); // automatic polling so new notifications appear without a manual refresh

/* ---------- utils ---------- */

function escapeHtml(s){
  if (s === null || s === undefined) return '';
  return String(s).replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}
function truncate(s, n){ return (s && s.length > n) ? s.slice(0, n) + '…' : (s || ''); }

loadComplaints();
loadAnnouncements();
