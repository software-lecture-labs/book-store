// The page texts in Turkish and English (NFR-4, ADR-0011). Turkish is the default; the choice is
// remembered in the browser, and for a signed-in customer also in the account (ACC-8), together with
// the colour theme. Error messages are chosen by the problem's code, not its English detail.

const STORAGE_KEY = 'bookstore.language';
const THEME_KEY = 'bookstore.theme';

/** The languages the pages are written in; the first is the default. */
export const LANGUAGES = ['tr', 'en'];

/** The colour themes; "system" follows the device's light or dark setting. */
export const THEMES = ['system', 'light', 'dark'];

let dictionary = {};
let current = LANGUAGES[0];

function stored(key) {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

function store(key, value) {
  try {
    localStorage.setItem(key, value);
  } catch {
    // Without storage the choice lasts for this page only.
  }
}

function storedLanguage() {
  return stored(STORAGE_KEY);
}

/** @returns {string} the colour theme remembered in the browser */
export function theme() {
  const remembered = stored(THEME_KEY);
  return THEMES.includes(remembered) ? remembered : THEMES[0];
}

function applyTheme(code) {
  if (code === 'light' || code === 'dark') {
    document.documentElement.dataset.theme = code;
  } else {
    delete document.documentElement.dataset.theme;
  }
}

// The theme is applied as soon as the module loads, before the page is drawn.
applyTheme(theme());

/**
 * Takes over the language and theme kept in a signed-in customer's account (ACC-8), so a choice made
 * on another device applies here too.
 *
 * @param {{language?: string, theme?: string}} preferences what the account says
 * @returns {Promise<void>} resolves once the dictionary of that language is loaded
 */
export async function adoptPreferences(preferences) {
  if (THEMES.includes(preferences?.theme)) {
    store(THEME_KEY, preferences.theme);
    applyTheme(preferences.theme);
  }
  if (LANGUAGES.includes(preferences?.language) && preferences.language !== current) {
    store(STORAGE_KEY, preferences.language);
    await loadDictionary();
  }
}

/** Loads the dictionary of the chosen language; call it before anything is shown. */
export async function loadDictionary() {
  const stored = storedLanguage();
  current = LANGUAGES.includes(stored) ? stored : LANGUAGES[0];
  document.documentElement.lang = current;
  const response = await fetch(`i18n/${current}.json`, { credentials: 'same-origin' });
  dictionary = await response.json();
}

/** @returns {string} the current language code */
export function language() {
  return current;
}

/**
 * Switches the language and shows the page again.
 *
 * @param {string} code "tr" or "en"
 */
export function switchLanguage(code) {
  store(STORAGE_KEY, code);
  location.reload();
}

/**
 * Returns a text.
 *
 * @param {string} key the dictionary key
 * @param {object} [values] values for "{name}" placeholders
 * @returns {string} the text, or the key itself if the dictionary lacks it
 */
export function t(key, values = {}) {
  let text = dictionary[key] ?? key;
  for (const [name, value] of Object.entries(values)) {
    text = text.replaceAll(`{${name}}`, String(value));
  }
  return text;
}

/**
 * Fills the elements marked with data-i18n (text), data-i18n-placeholder, data-i18n-title and data-i18n-label (aria-label).
 *
 * @param {ParentNode} [root] where to look
 */
export function translate(root = document) {
  root.querySelectorAll('[data-i18n]').forEach((element) => {
    element.textContent = t(element.dataset.i18n);
  });
  root.querySelectorAll('[data-i18n-placeholder]').forEach((element) => {
    element.placeholder = t(element.dataset.i18nPlaceholder);
  });
  root.querySelectorAll('[data-i18n-title]').forEach((element) => {
    element.title = t(element.dataset.i18nTitle);
  });
  root.querySelectorAll('[data-i18n-label]').forEach((element) => {
    element.setAttribute('aria-label', t(element.dataset.i18nLabel));
  });
}

function locale() {
  return current === 'tr' ? 'tr-TR' : 'en-GB';
}

/**
 * Formats money as the API writes it.
 *
 * @param {{amount: number, currency: string}} money the amount
 * @returns {string} for example "95,00 ₺"
 */
export function formatMoney(money) {
  return new Intl.NumberFormat(locale(), { style: 'currency', currency: money.currency, currencyDisplay: 'narrowSymbol' }).format(money.amount);
}

/**
 * Formats a moment of the API.
 *
 * @param {string} instant an ISO-8601 instant
 * @returns {string} the local date and time
 */
export function formatDateTime(instant) {
  return new Intl.DateTimeFormat(locale(), { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(instant));
}

/**
 * Formats a calendar day of the API.
 *
 * @param {string} day an ISO-8601 date such as 2026-12-31
 * @returns {string} the local date
 */
export function formatDate(day) {
  const [year, month, date] = day.split('-').map(Number);
  return new Intl.DateTimeFormat(locale(), { dateStyle: 'medium' }).format(new Date(year, month - 1, date));
}

/**
 * Returns the message for a failed call: the text for its problem code if there is one, else the
 * server's own detail.
 *
 * @param {{code?: string, message?: string}} error the failure
 * @returns {string} the message
 */
export function problemMessage(error) {
  const key = `problem.${error?.code}`;
  if (error?.code && key in dictionary) {
    return t(key);
  }
  return error?.message || t('problem.unknown');
}
