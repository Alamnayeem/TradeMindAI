// Dashboard <-> Android.
// post(): fire and forget. request(): returns a Promise that Android answers through
// window.TradeMind.onResult(id, ok, data). Android accepts only a fixed list of action names.

const pending = new Map();
let seq = 0;

export function hasNative() {
  return typeof window.TradeMindNative !== 'undefined' &&
    typeof window.TradeMindNative.post === 'function';
}

export function post(action, payload) {
  if (!hasNative()) return false;
  try {
    window.TradeMindNative.post(action, JSON.stringify(payload || {}));
    return true;
  } catch (err) {
    console.error('Bridge error', err);
    return false;
  }
}

export function request(action, payload) {
  return new Promise((resolve, reject) => {
    if (!hasNative()) {
      reject(new Error('Open this screen inside the TradeMind AI Android app.'));
      return;
    }
    seq += 1;
    const id = 'r' + seq + '_' + Date.now().toString(36);
    const timer = setTimeout(() => {
      pending.delete(id);
      reject(new Error('The request took too long. Check your internet and try again.'));
    }, 75000);
    pending.set(id, { resolve, reject, timer });
    if (!post(action, Object.assign({}, payload, { _id: id }))) {
      clearTimeout(timer);
      pending.delete(id);
      reject(new Error('Could not reach the app.'));
    }
  });
}

export function settle(id, ok, data) {
  const p = pending.get(id);
  if (!p) return;
  clearTimeout(p.timer);
  pending.delete(id);
  if (ok) p.resolve(data);
  else p.reject(new Error((data && data.error) || 'Request failed'));
}
