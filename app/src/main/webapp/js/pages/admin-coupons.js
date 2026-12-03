// Discount coupons (ADM-10, ORD-13): a code, a percentage and a last day; a switch stops a coupon
// from being used without deleting it, so the orders that used it still name it.

import { api } from '../api.js';
import { $, fill, formValues, h } from '../dom.js';
import { formatDate, t } from '../i18n.js';
import { busy, showError, showMessage } from '../layout.js';
import { startAdminPage } from '../admin.js';

await startAdminPage();
const form = $('#new-coupon');
await show();

form.addEventListener('submit', (event) => {
  event.preventDefault();
  busy(form, async () => {
    const values = formValues(form);
    const created = await api.post('/admin/coupons',
      { code: values.code, percent: Number(values.percent), lastDay: values.lastDay });
    form.reset();
    showMessage(t('admin.couponCreated', { code: created.code }), 'success');
    await show();
  }, form);
});

async function show() {
  try {
    const coupons = await api.get('/admin/coupons');
    fill($('#coupons'), coupons.length === 0
      ? h('tr', {}, h('td', { colspan: 5, class: 'empty' }, t('admin.noCoupons')))
      : coupons.map(row));
  } catch (error) {
    showError(error);
  }
}

function row(coupon) {
  const active = h('input', {
    type: 'checkbox', checked: coupon.active, 'aria-label': t('admin.couponOnOf', { code: coupon.code }),
  });
  active.addEventListener('change', () => busy(active, async () => {
    try {
      const changed = await api.put(`/admin/coupons/${encodeURIComponent(coupon.code)}/active`, { active: active.checked });
      showMessage(t(changed.active ? 'admin.couponSwitchedOn' : 'admin.couponSwitchedOff', { code: coupon.code }), 'success');
      await show();
    } catch (error) {
      active.checked = !active.checked;
      throw error;
    }
  }));
  return h('tr', { class: coupon.usable ? null : 'muted' },
    h('td', {}, h('code', {}, coupon.code)),
    h('td', { class: 'number' }, `%${coupon.percent}`),
    h('td', {}, formatDate(coupon.lastDay)),
    h('td', {}, t(coupon.usable ? 'admin.couponUsable' : 'admin.couponNotUsable')),
    h('td', {}, active));
}
