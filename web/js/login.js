// If already logged in, skip straight to the right dashboard.
(function redirectIfLoggedIn(){
  const user = Auth.getUser();
  if (user && Auth.getToken()) goToDashboard(user.role);
})();

function goToDashboard(role){
  if (role === 'STUDENT') window.location.href = '/student.html';
  else if (role === 'STAFF') window.location.href = '/staff.html';
  else if (role === 'ADMIN') window.location.href = '/admin.html';
}

document.getElementById('loginForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const btn = document.getElementById('loginBtn');
  const errorBox = document.getElementById('errorBox');
  errorBox.innerHTML = '';
  btn.disabled = true;
  btn.textContent = 'Signing in…';

  try {
    const email = document.getElementById('email').value.trim();
    const password = document.getElementById('password').value;
    const data = await api('/login', { method:'POST', body:{ email, password } });
    Auth.setSession(data.token, data.user);
    goToDashboard(data.user.role);
  } catch (err) {
    errorBox.innerHTML = `<div class="error-text">${err.message}</div>`;
    btn.disabled = false;
    btn.textContent = 'Sign in';
  }
});
