// Placing an order (ORD-1 – ORD-4): a saved address, a payment method and the cart as the server
// sees it now. If the cart changed on the way, the server says what changed and nothing is ordered.
// A discount code (ORD-13) is checked when applied and again by the server when the order is placed.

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
let coupon = null;
let lastCart = null;

await Promise.all([showAddresses(), showSummary()]);

applyCoupon.addEventListener('click', () => busy(applyCoupon, async () => {
  const code = couponInput.value.trim();
  if (!code) {
    useCoupon(null);
    return;
  }
  try {
    const found = await api.get(`/coupons/${encodeURIComponent(code)}`);
    clearMessages();
    couponInput.value = found.code;
    useCoupon(found);
  } catch (error) {
    useCoupon(null);
    throw error;
  }
}));
couponInput.addEventListener('input', () => {
  if (coupon && couponInput.value.trim() !== coupon.code) {
    useCoupon(null);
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
        addressId: Number(values.addressId), paymentMethod: values.paymentMethod, couponCode: coupon?.code ?? null,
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
    fill(box,
      h('ul', { class: 'hint' }, cart.lines.map((line) =>
        h('li', {}, `${line.quantity} × ${line.title} — ${formatMoney(line.lineTotal)}`))),
      totalsWithCoupon(cart));
  } catch (error) {
    showError(error);
  }
}

function useCoupon(found) {
  coupon = found;
  fill($('#coupon-status'), found ? t('checkout.couponApplied', { code: found.code, percent: found.percent }) : null);
  if (lastCart && lastCart.lines.length > 0) {
    $('#summary .totals').replaceWith(totalsWithCoupon(lastCart));
  }
}

// The same sums as the server: the discount is a share of the subtotal rounded to the cent, and the
// shipping cost still depends on the subtotal before it.
function totalsWithCoupon(cart) {
  const cents = (money) => Math.round(Number(money.amount) * 100);
  const money = (amountInCents) => ({ amount: amountInCents / 100, currency: cart.total.currency });
  const discount = coupon ? Math.round(cents(cart.subtotal) * coupon.percent / 100) : 0;
  const shipping = cents(cart.shippingCost);
  return h('dl', { class: 'totals' },
    h('dt', {}, t('cart.subtotal')), h('dd', {}, formatMoney(cart.subtotal)),
    coupon ? [h('dt', {}, t('checkout.discount', { code: coupon.code })), h('dd', {}, '−', formatMoney(money(discount)))] : null,
    h('dt', {}, t('cart.shipping')), h('dd', {}, shipping === 0 ? t('cart.freeShipping') : formatMoney(cart.shippingCost)),
    h('dt', { class: 'grand' }, t('cart.total')),
    h('dd', { class: 'grand' }, formatMoney(money(cents(cart.subtotal) - discount + shipping))));
}
