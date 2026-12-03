// The administrator's overview (ADM-8): books on sale, books running low and orders waiting to be
// shipped. The numbers come from the catalog and the sales module separately (ADR-0021). The
// low-stock threshold can be changed here and is remembered on this browser (ADM-9).

import { api } from '../api.js';
import { $, fill, h } from '../dom.js';
import { formatDateTime, formatMoney, t } from '../i18n.js';
import { showError } from '../layout.js';
import { lowStockThreshold, rememberLowStockThreshold, startAdminPage } from '../admin.js';

await startAdminPage();
const threshold = $('#low-stock-below');
threshold.value = lowStockThreshold();
threshold.addEventListener('change', async () => {
  const chosen = Number(threshold.value);
  if (!Number.isInteger(chosen) || chosen < 1 || chosen > 1000) {
    threshold.value = lowStockThreshold();
    return;
  }
  rememberLowStockThreshold(chosen);
  await show();
});
await show();

async function show() {
  try {
    const [stats, waiting] = await Promise.all([
      api.get(`/admin/books/stats?lowStockBelow=${lowStockThreshold()}`),
      api.get('/admin/orders?status=PAID&size=5'),
    ]);
    fill($('#figures'),
      figure(t('admin.booksOnSale'), stats.activeBooks, t('admin.ofTotal', { total: stats.totalBooks })),
      figure(t('admin.runningLow'), stats.lowStock.length, t('admin.fewerThan', { count: stats.lowStockBelow })),
      figure(t('admin.toShip'), waiting.totalElements, t('status.PAID')));
    fill($('#low-stock'), stats.lowStock.length === 0
      ? h('p', { class: 'hint' }, t('admin.noLowStock'))
      : h('div', { class: 'table-wrap' }, h('table', {},
        h('thead', {}, h('tr', {}, h('th', {}, t('cart.book')), h('th', { class: 'number' }, t('admin.stock')))),
        h('tbody', {}, stats.lowStock.map((book) => h('tr', {},
          h('td', {}, h('a', { href: `admin-book.html?id=${book.id}` }, book.title), h('div', { class: 'hint' }, book.authorNames)),
          h('td', { class: 'number' }, book.stock)))))));
    fill($('#waiting-orders'), waiting.totalElements === 0
      ? h('p', { class: 'hint' }, t('admin.noWaitingOrders'))
      : [h('ul', { class: 'plain-list' }, waiting.content.map((order) => h('li', {},
        h('a', { href: `admin-orders.html?number=${encodeURIComponent(order.orderNumber)}` }, order.orderNumber),
        ` · ${formatDateTime(order.placedAt)} · ${formatMoney(order.total)}`))),
      h('p', {}, h('a', { href: 'admin-orders.html?status=PAID' }, t('admin.allWaitingOrders')))]);
  } catch (error) {
    showError(error);
  }
}

function figure(label, value, note) {
  return h('div', { class: 'figure panel' }, h('span', { class: 'figure-label' }, label),
    h('strong', { class: 'figure-value' }, value), h('span', { class: 'hint' }, note));
}
