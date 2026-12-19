import { post, hasNative } from './bridge.js';
import { DEFAULT_STATE } from './data.js';
import { renderFeatures, renderState, showPage, showToast } from './render.js';

let state = JSON.parse(JSON.stringify(DEFAULT_STATE));
let page = 'home';

function navigate(name) {
  page = name === 'settings' ? 'settings' : 'home';
  showPage(page);
}

function setState(next) {
  state = Object.assign({}, state, next);
  renderState(state);
}

// Called by Android for the system Back button. Returns true if the dashboard handled it.
function back() {
  if (page === 'settings') {
    navigate('home');
    return true;
  }
  return false;
}

function saveSettings(patch) {
  state.settings = Object.assign({}, state.settings, patch);
  renderState(state);
  post('save_settings', patch);
}

function native(action) {
  if (!post(action)) showToast('Open this screen inside the TradeMind AI Android app.');
}

document.addEventListener('click', (ev) => {
  const el = ev.target.closest('[data-action]');
  if (!el || el.disabled) return;
  switch (el.dataset.action) {
    case 'start': native('start_assistant'); break;
    case 'stop': native('stop_assistant'); break;
    case 'overlay': native('request_overlay_permission'); break;
    case 'notifications': native('request_notification_permission'); break;
    case 'open-settings': navigate('settings'); break;
    case 'back': navigate('home'); break;
    case 'size': saveSettings({ buttonSize: el.dataset.value }); break;
    case 'soon':
      showToast(el.dataset.name + ' is coming soon. It is not available in Phase 1.');
      break;
    default: break;
  }
});

const range = document.getElementById('opacityRange');
range.addEventListener('input', () => {
  document.getElementById('opacityLabel').textContent = range.value + '%';
});
range.addEventListener('change', () => {
  saveSettings({ buttonOpacity: parseInt(range.value, 10) });
});
document.getElementById('positionSelect').addEventListener('change', (ev) => {
  saveSettings({ defaultPosition: ev.target.value });
});

// API used by the Android side (see WebViewController.kt).
window.TradeMind = { setState, navigate, back };

renderFeatures();
renderState(state);
if (hasNative()) {
  post('ready');
} else {
  showToast('Preview mode: no Android app detected.');
}
