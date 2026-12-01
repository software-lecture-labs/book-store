// Placing an order (ORD-1 – ORD-4): a saved address, a payment method and the cart as the server
// sees it now. If the cart changed on the way, the server says what changed and nothing is ordered.
// A discount code (ORD-13) is applied by asking the server for a quote: the server works out the
// discount and the total with the same rules as the order, so this page shows amounts and never
// does sums itself. The server checks the code again when the order is placed.

import { api } from '../api.js';
import { $, fill, formValues, h } from '../dom.js';
import { formatMoney, t } from '../i18n.js';
import { busy, clearMessages, refreshCartBadge, showError, showMessage, startPage } from '../layout.js';
import { showNotices } from '../cart-view.js';

await startPage({ signInRequired: true });

// One key per visit of this page: pressing the button twice, or again after a network error, places
// one order (ADR-0022). Random bytes work on plain HTTP too, where crypto.randomUUID is missing.
const idempotencyKey = Array.from(crypto.getRandomValues(new Uint8Array(16)),
  (byte) => byte.toString(16).padStart(2, '0')).join('');
const form = $('#checkout');
const couponInput = $('#couponCode');
const applyCoupon = $('#apply-coupon');
let quote = null; // the server's amounts with the applied coupon, or null without one
let lastCart = null;

await Promise.all([showAddresses(), showSummary()]);

applyCoupon.addEventListener('click', () => busy(applyCoupon, async () => {
  const code = couponInput.value.trim();
  if (!code) {
    useQuote(null);
    return;
  }
  try {
    const priced = await api.post('/orders/quote', { couponCode: code });
    clearMessages();
    couponInput.value = priced.couponCode;
    useQuote(priced);
  } catch (error) {
    useQuote(null);
    throw error;
  }
}));
couponInput.addEventListener('input', () => {
  if (quote && couponInput.value.trim() !== quote.couponCode) {
    useQuote(null);
  }
});
couponInput.addEventListener('keydown', (event) => {
  if (event.key === 'Enter') {
    event.preventDefault();
    applyCoupon.click();
  }
});

form.addEventListener('submit', (event) => {
  event.preventDefault();
  busy(form, async () => {
    const values = formValues(form);
    if (!values.addressId) {
      showMessage(t('checkout.chooseAddress'), 'error');
      return;
    }
    try {
      const order = await api.post('/orders', {
        addressId: Number(values.addressId), paymentMethod: values.paymentMethod, couponCode: quote?.couponCode ?? null,
      }, { 'Idempotency-Key': idempotencyKey });
      location.href = `orders.html?number=${encodeURIComponent(order.orderNumber)}&placed=1`;
    } catch (error) {
      await showSummary();
      throw error;
    }
  }, form);
});

async function showAddresses() {
  try {
    const profile = await api.get('/me');
    const box = $('#addresses');
    if (profile.addresses.length === 0) {
      fill(box, h('p', { class: 'hint' }, t('checkout.noAddress')));
      return;
    }
    fill(box, profile.addresses.map((saved) => h('label', { class: 'choice' },
      h('input', { type: 'radio', name: 'addressId', value: saved.id, checked: saved.isDefault }),
      h('span', {}, h('strong', {}, saved.label), h('br'), saved.address.recipient, ', ', saved.address.line, ', ',
        saved.address.district, ' / ', saved.address.city, ' ', saved.address.postalCode))));
  } catch (error) {
    showError(error);
  }
}

async function showSummary() {
  try {
    const cart = await api.get('/cart');
    lastCart = cart;
    refreshCartBadge(cart);
    showNotices($('#notices'), cart.notices);
    const box = $('#summary');
    if (cart.lines.length === 0) {
      fill(box, h('p', { class: 'empty' }, t('cart.empty'), ' ', h('a', { href: 'index.html' }, t('cart.browse'))));
      form.querySelector('button[type="submit"]').disabled = true;
      return;
    }
    if (quote) {
      // The cart or the coupon may have changed: ask again, and drop a coupon that no longer works.
      quote = await api.post('/orders/quote', { couponCode: quote.couponCode }).catch(() => null);
      showCouponStatus();
    }
    fill(box,
      h('ul', { class: 'hint' }, cart.lines.map((line) =>
        h('li', {}, `${line.quantity} × ${line.title} — ${formatMoney(line.lineTotal)}`))),
      totals());
  } catch (error) {
    showError(error);
  }
}

function useQuote(priced) {
  quote = priced;
  showCouponStatus();
  if (lastCart && lastCart.lines.length > 0) {
    $('#summary .totals').replaceWith(totals());
  }
}

function showCouponStatus() {
  fill($('#coupon-status'), quote
    ? t('checkout.couponApplied', { code: quote.couponCode, percent: quote.couponPercent }) : null);
}

// Only the server's amounts: the quote's with a coupon, the cart's without one.
function totals() {
  const amounts = quote ?? { ...lastCart, discount: null };
  return h('dl', { class: 'totals' },
    h('dt', {}, t('cart.subtotal')), h('dd', {}, formatMoney(amounts.subtotal)),
    quote ? [h('dt', {}, t('checkout.discount', { code: quote.couponCode })),
      h('dd', {}, '−', formatMoney(quote.discount))] : null,
    h('dt', {}, t('cart.shipping')),
    h('dd', {}, Number(amounts.shippingCost.amount) === 0 ? t('cart.freeShipping') : formatMoney(amounts.shippingCost)),
    h('dt', { class: 'grand' }, t('cart.total')), h('dd', { class: 'grand' }, formatMoney(amounts.total)));
}
