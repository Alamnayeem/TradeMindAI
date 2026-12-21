import { post, hasNative, settle } from './bridge.js';
import { DEFAULT_STATE } from './data.js';
import { renderState, showPage, showToast } from './render.js';
import { $ } from './dom.js';
import * as market from './pages/market.js';
import * as ask from './pages/ask.js';
import * as monitor from './pages/monitor.js';
import * as alerts from './pages/alerts.js';

const PAGES = ['home', 'market', 'ask', 'monitor', 'alerts', 'settings'];

let state = JSON.parse(JSON.stringify(DEFAULT_STATE));
let page = 'home';

function navigate(name) {
  page = PAGES.includes(name) ? name : 'home';
  showPage(page);
  if (page === 'market') market.onShow();
  if (page === 'monitor') monitor.onShow();
  if (page === 'alerts') alerts.onShow();
}

function setState(next) {
  state = Object.assign({}, state, next);
  renderState(state);
  monitor.onState(state);
}

// Android's Back button: Settings and the other tabs go back to Home first.
function back() {
  if (page !== 'home') {
    navigate('home');
    return true;
  }
  return false;
}

function saveSettings(patch) {
  state.settings = Object.assign({}, state.settings, patch);
  // Never keep the API key in the page state after sending it.
  delete state.settings.geminiKey;
  renderState(state);
  post('save_settings', patch);
}

function native(action) {
  if (!post(action)) showToast('Open this screen inside the TradeMind AI Android app.');
}

function saveKey(clearKey) {
  const input = $('geminiKey');
  const value = clearKey ? '' : input.value.trim();
  if (!clearKey && !value) {
    showToast('Paste your Gemini key first');
    return;
  }
  post('save_settings', { geminiKey: value });
  input.value = '';
  showToast(clearKey ? 'Key removed' : 'Key saved on this phone');
}

document.addEventListener('click', (ev) => {
  const node = ev.target.closest('[data-action]');
  if (!node || node.disabled) return;
  const action = node.dataset.action;
  if (market.handle(action, node) || ask.handle(action, node) || monitor.handle(action, node) || alerts.handle(action, node)) return;
  switch (action) {
    case 'start': native('start_assistant'); break;
    case 'stop': native('stop_assistant'); break;
    case 'overlay': native('request_overlay_permission'); break;
    case 'notifications': native('request_notification_permission'); break;
    case 'open-settings': navigate('settings'); break;
    case 'back': navigate('home'); break;
    case 'tab': navigate(node.dataset.page); break;
    case 'size': saveSettings({ buttonSize: node.dataset.value }); break;
    case 'key-save': saveKey(false); break;
    case 'key-clear': saveKey(true); break;
    case 'model-save': saveSettings({ geminiModel: $('geminiModel').value.trim() }); showToast('Model name saved'); break;
    case 'screen-help':
      showToast(state.serviceRunning
        ? 'Open your chart app, tap the round button, then Analyze Screen.'
        : 'Start the assistant first, then open your chart app and tap the round button.');
      break;
    default: break;
  }
});

const range = $('opacityRange');
range.addEventListener('input', () => {
  $('opacityLabel').textContent = range.value + '%';
});
range.addEventListener('change', () => saveSettings({ buttonOpacity: parseInt(range.value, 10) }));
$('positionSelect').addEventListener('change', (ev) => saveSettings({ defaultPosition: ev.target.value }));
$('aiMode').addEventListener('change', (ev) => saveSettings({ aiMode: ev.target.value }));
$('uploadShots').addEventListener('change', (ev) => saveSettings({ uploadScreenshots: ev.target.checked }));
$('notifySignal').addEventListener('change', (ev) => saveSettings({ notifySignalChange: ev.target.checked }));

// API used by the Android side (see WebViewController.kt).
window.TradeMind = {
  setState,
  navigate,
  back,
  onResult: settle,
  onMonitor: (snapshot) => monitor.onMonitor(snapshot)
};

ask.init();
alerts.init();
renderState(state);
showPage('home');
if (hasNative()) {
  post('ready');
} else {
  showToast('Preview mode: no Android app detected.');
}
