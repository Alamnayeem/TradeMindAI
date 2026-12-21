import { featureList } from './data.js';
import { $, el, clear } from './dom.js';

function setStatus(node, text, tone) {
  node.textContent = text;
  node.className = 'status ' + tone;
}

export function renderFeatures(state) {
  const box = $('features');
  clear(box);
  for (const f of featureList(state)) {
    const card = el('div', 'feature');
    const top = el('div', 'top');
    top.append(el('b', null, f.name), el('em', 'badge ' + f.tone, f.status));
    card.append(top, el('p', null, f.desc));
    box.append(card);
  }
}

export function renderState(state) {
  const running = !!state.serviceRunning;
  const monitor = !!state.monitorRunning;
  const s = state.settings || {};

  $('versionChip').textContent = 'v' + state.version;
  $('footVersion').textContent = state.version;
  $('setVersion').textContent = state.version;
  $('setSdk').textContent = state.sdk ? String(state.sdk) : '-';

  const pill = $('assistantPill');
  pill.textContent = running ? 'ON' : 'OFF';
  pill.className = 'pill ' + (running ? 'on' : 'off');
  $('assistantHint').textContent = running
    ? 'The floating assistant is active. Open any chart app and tap the round button.'
    : 'The floating assistant is not running.';

  setStatus($('stAssistant'), running ? 'ON' : 'OFF', running ? 'on' : 'off');
  setStatus($('stService'), running ? 'Running' : 'Stopped', running ? 'on' : 'off');
  setStatus($('stMonitor'), monitor ? 'Running' : 'Stopped', monitor ? 'on' : 'off');
  setStatus($('stOverlay'), state.overlayGranted ? 'Granted' : 'Required', state.overlayGranted ? 'on' : 'off');
  setStatus($('stNotif'), state.notificationsEnabled ? 'Enabled' : 'Disabled', state.notificationsEnabled ? 'on' : 'warn');
  setStatus($('setOverlay'), state.overlayGranted ? 'Granted' : 'Required', state.overlayGranted ? 'on' : 'off');
  setStatus($('setNotif'), state.notificationsEnabled ? 'Enabled' : 'Disabled', state.notificationsEnabled ? 'on' : 'warn');

  $('overlayBtn').textContent = state.overlayGranted ? 'Overlay permission granted' : 'Grant overlay permission';
  $('notifBtn').textContent = state.notificationsEnabled ? 'Notifications enabled' : 'Enable notifications';

  document.querySelectorAll('[data-role="start"]').forEach((b) => { b.disabled = running; });
  document.querySelectorAll('[data-role="stop"]').forEach((b) => { b.disabled = !running; });

  document.querySelectorAll('#sizeGroup button').forEach((b) => {
    b.classList.toggle('active', b.dataset.value === s.buttonSize);
  });
  const range = $('opacityRange');
  if (document.activeElement !== range) range.value = String(s.buttonOpacity);
  $('opacityLabel').textContent = s.buttonOpacity + '%';
  $('positionSelect').value = s.defaultPosition;

  $('aiMode').value = s.aiMode || 'auto';
  const model = $('geminiModel');
  if (document.activeElement !== model) model.value = s.geminiModel || '';
  $('uploadShots').checked = !!s.uploadScreenshots;
  $('notifySignal').checked = s.notifySignalChange !== false;
  $('keyStatus').textContent = s.geminiKeySet
    ? 'A Gemini key is saved on this phone.'
    : 'No key saved. Offline mode is used.';
  $('askMode').textContent = s.geminiKeySet && s.aiMode === 'auto'
    ? 'Gemini is on: analysis questions get a written explanation based on live Binance data. Commands and prices stay offline.'
    : 'Offline mode: answers use live Binance data and the on-device analysis. Type "help" to see what I understand.';

  renderFeatures(state);
}

const TAB_PAGES = ['home', 'market', 'ask', 'monitor', 'alerts'];

export function showPage(name) {
  for (const p of ['home', 'market', 'ask', 'monitor', 'alerts', 'settings']) {
    $('page-' + p).classList.toggle('active', p === name);
  }
  const settings = name === 'settings';
  $('settingsBtn').classList.toggle('hidden', settings);
  $('backBtn').classList.toggle('hidden', !settings);
  $('tabbar').classList.toggle('hidden', settings);
  document.querySelectorAll('#tabbar button').forEach((b) => {
    b.classList.toggle('active', b.dataset.page === name && TAB_PAGES.includes(name));
  });
  window.scrollTo(0, 0);
}

let toastTimer = null;
export function showToast(message) {
  const t = $('toast');
  t.textContent = message;
  t.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('show'), 3200);
}
