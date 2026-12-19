// Dashboard -> Android. Only one native method exists: TradeMindNative.post(action, payloadJson).
// The native side accepts a fixed list of action names and ignores everything else.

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
