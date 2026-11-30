// Asking for a link to choose a new password (ACC-9). The answer is the same whether or not the
// address is registered.

import { api } from '../api.js';
import { $, formValues } from '../dom.js';
import { t } from '../i18n.js';
import { busy, showMessage, startPage } from '../layout.js';

await startPage();
const form = $('#forgot-password');

form.addEventListener('submit', (event) => {
  event.preventDefault();
  busy(form, async () => {
    await api.post('/password-resets', formValues(form));
    form.reset();
    showMessage(t('forgot.sent'), 'success');
  }, form);
});
