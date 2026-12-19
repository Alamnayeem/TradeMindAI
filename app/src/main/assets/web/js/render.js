import { FEATURES } from './data.js';

const $ = (id) => document.getElementById(id);

function setStatus(el, text, tone) {
  el.textContent = text;
  el.className = 'status ' + tone;
}

export function renderFeatures() {
  const box = $('features');
  box.textContent = '';
  for (const f of FEATURES) {
    const card = document.createElement('div');
    card.className = 'feature';
    const top = document.createElement('div');
    top.className = 'top';
    const name = document.createElement('b');
    name.textContent = f.name;
    const badge = document.createElement('em');
    badge.className = 'badge';
    badge.textContent = f.status;
    top.append(name, badge);
    const desc = document.createElement('p');
    desc.textContent = f.desc;
    card.append(top, desc);
    box.append(card);
  }
}

export function renderState(state) {
  const running = !!state.serviceRunning;

  $('versionChip').textContent = 'v' + state.version;
  $('footVersion').textContent = state.version;
  $('setVersion').textContent = state.version;
  $('setSdk').textContent = state.sdk ? String(state.sdk) : '-';

  const pill = $('assistantPill');
  pill.textContent = running ? 'ON' : 'OFF';
  pill.className = 'pill ' + (running ? 'on' : 'off');
  $('assistantHint').textContent = running
    ? 'The floating assistant is active. Look for the round button over other apps.'
    : 'The floating assistant is not running.';

  setStatus($('stAssistant'), running ? 'ON' : 'OFF', running ? 'on' : 'off');
  setStatus($('stService'), running ? 'Running' : 'Stopped', running ? 'on' : 'off');
  setStatus($('stOverlay'), state.overlayGranted ? 'Granted' : 'Required', state.overlayGranted ? 'on' : 'off');
  setStatus($('stNotif'), state.notificationsEnabled ? 'Enabled' : 'Disabled', state.notificationsEnabled ? 'on' : 'warn');
  setStatus($('setOverlay'), state.overlayGranted ? 'Granted' : 'Required', state.overlayGranted ? 'on' : 'off');
  setStatus($('setNotif'), state.notificationsEnabled ? 'Enabled' : 'Disabled', state.notificationsEnabled ? 'on' : 'warn');

  $('overlayBtn').textContent = state.overlayGranted ? 'Overlay permission granted' : 'Grant overlay permission';
  $('notifBtn').textContent = state.notificationsEnabled ? 'Notifications enabled' : 'Enable notifications';

  document.querySelectorAll('[data-role="start"]').forEach((b) => { b.disabled = running; });
  document.querySelectorAll('[data-role="stop"]').forEach((b) => { b.disabled = !running; });

  const s = state.settings || {};
  document.querySelectorAll('#sizeGroup button').forEach((b) => {
    b.classList.toggle('active', b.dataset.value === s.buttonSize);
  });
  const range = $('opacityRange');
  if (document.activeElement !== range) range.value = String(s.buttonOpacity);
  $('opacityLabel').textContent = s.buttonOpacity + '%';
  $('positionSelect').value = s.defaultPosition;
}

export function showPage(name) {
  const settings = name === 'settings';
  $('page-home').classList.toggle('active', !settings);
  $('page-settings').classList.toggle('active', settings);
  $('settingsBtn').classList.toggle('hidden', settings);
  $('backBtn').classList.toggle('hidden', !settings);
  window.scrollTo(0, 0);
}

let toastTimer = null;
export function showToast(message) {
  const t = $('toast');
  t.textContent = message;
  t.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove('show'), 2600);
}
