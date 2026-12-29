document.getElementById('registerForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const btn = document.getElementById('registerBtn');
  const errorBox = document.getElementById('errorBox');
  errorBox.innerHTML = '';
  btn.disabled = true;
  btn.textContent = 'Creating account…';

  try {
    const body = {
      name: document.getElementById('name').value.trim(),
      email: document.getElementById('email').value.trim(),
      rollNo: document.getElementById('rollNo').value.trim(),
      department: document.getElementById('department').value.trim(),
      roomNo: document.getElementById('roomNo').value.trim(),
      phone: document.getElementById('phone').value.trim(),
      password: document.getElementById('password').value
    };
    const data = await api('/register', { method:'POST', body });
    Auth.setSession(data.token, data.user);
    window.location.href = '/student.html';
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
    btn.disabled = false;
    btn.textContent = 'Create account';
  }
});
