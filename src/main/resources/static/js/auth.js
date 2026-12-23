'use strict';

const form = document.getElementById('authForm');
const feedback = document.getElementById('feedback');
const csrfHeader = document.querySelector('meta[name="csrf-header"]').content;
const csrfToken = document.querySelector('meta[name="csrf-token"]').content;
const isRegister = form.dataset.mode === 'register';

function showMessage(message, success = false) {
    feedback.hidden = false;
    feedback.classList.toggle('success', success);
    feedback.textContent = message;
}

if (!isRegister && new URLSearchParams(location.search).has('registered')) {
    showMessage('Account created. You can now sign in.', true);
}

form.addEventListener('submit', async event => {
    event.preventDefault();
    const username = form.elements.username.value.trim();
    const password = form.elements.password.value;
    if (isRegister && password !== form.elements.confirm.value) {
        showMessage('Passwords do not match.');
        return;
    }
    const submit = form.querySelector('button[type="submit"]');
    submit.disabled = true;
    feedback.hidden = true;
    try {
        const response = await fetch(isRegister ? '/api/auth/register' : '/api/auth/login', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {
                [csrfHeader]: csrfToken,
                'Content-Type': isRegister ? 'application/json' : 'application/x-www-form-urlencoded',
                'Accept': 'application/json'
            },
            body: isRegister ? JSON.stringify({username, password}) : new URLSearchParams({username, password})
        });
        if (response.ok) {
            location.assign(isRegister ? '/login?registered=1' : '/products');
            return;
        }
        const data = await response.json().catch(() => ({}));
        const detail = Object.entries(data.errors || {}).map(([field, message]) => field + ': ' + message);
        showMessage([data.message || 'Request failed', ...detail].join('\n'));
    } catch (error) {
        showMessage('Unable to connect. Please try again.');
    } finally {
        submit.disabled = false;
    }
});
