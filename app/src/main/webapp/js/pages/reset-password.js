// Choosing a new password with the token of a reset link (ACC-9).

import { api } from '../api.js';
import { $, formValues, param } from '../dom.js';
import { t } from '../i18n.js';
import { busy, showMessage, startPage } from '../layout.js';

await startPage();
const form = $('#reset-password');
const token = param('token');

if (!token) {
  showMessage(t('reset.noToken'), 'error');
  form.querySelector('button[type="submit"]').disabled = true;
}

form.addEventListener('submit', (event) => {
  event.preventDefault();
  busy(form, async () => {
    await api.put('/password-resets', { token, ...formValues(form) });
    location.href = 'login.html?reset=1';
  }, form);
});
