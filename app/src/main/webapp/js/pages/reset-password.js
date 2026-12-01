// Choosing a new password with the token of a reset link (ACC-9).

import { api } from '../api.js';
import { $, formValues } from '../dom.js';
import { t } from '../i18n.js';
import { busy, showMessage, startPage } from '../layout.js';

await startPage();
const form = $('#reset-password');
// The token comes in the fragment (#token=…), which the browser never sends to a server. It is taken
// out of the address bar at once, so it is neither in the history nor in a bookmark of this page.
const token = new URLSearchParams(location.hash.slice(1)).get('token');
history.replaceState(null, '', location.pathname);
// Opening another link while this page is open changes only the fragment, which loads nothing: start over.
window.addEventListener('hashchange', () => location.reload());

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
