// Tiny DOM helpers. Text is always set with textContent, never innerHTML.

export const $ = (id) => document.getElementById(id);

export function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

export function clear(node) {
  while (node.firstChild) node.removeChild(node.firstChild);
}

export function fmt(n) {
  if (n === null || n === undefined || Number.isNaN(Number(n))) return '-';
  const v = Number(n);
  const digits = Math.abs(v) >= 1000 ? 2 : Math.abs(v) >= 1 ? 4 : 6;
  return v.toLocaleString('en-US', { maximumFractionDigits: digits, minimumFractionDigits: Math.abs(v) >= 1000 ? 2 : 0 });
}

export function biasClass(bias) {
  if (bias === 'BULLISH') return 'bull';
  if (bias === 'BEARISH') return 'bear';
  return 'neut';
}

export function signed(n, digits) {
  const v = Number(n);
  return (v > 0 ? '+' : '') + v.toFixed(digits === undefined ? 0 : digits);
}
