import { request } from '../bridge.js';
import { $, el, clear } from '../dom.js';
import { showToast } from '../render.js';

let monitorRunning = false;

function updateForm() {
  const type = $('alType').value;
  const needsValue = type !== 'signal_flip';
  $('alValue').disabled = !needsValue;
  $('alValueLabel').textContent = type.startsWith('price') ? 'Price (USDT)' : type.startsWith('rsi') ? 'RSI level (0-100)' : 'Not needed';
  $('alValue').placeholder = type.startsWith('rsi') ? '70' : '70000';
  if (!needsValue) $('alValue').value = '';
}

function render(data) {
  monitorRunning = !!data.monitorRunning;
  $('alHint').textContent = monitorRunning
    ? 'Live Monitor is running, so your alerts are being checked.'
    : 'Alerts are only checked while Live Monitor is running. Start it in the Monitor tab.';
  const box = $('alList');
  clear(box);
  for (const r of data.items) {
    const item = el('div', 'item');
    const top = el('div', 'row');
    top.append(el('b', null, r.text));
    top.append(el('span', 'tag ' + (r.active ? 'bull' : 'neut'), r.active ? 'ACTIVE' : 'TRIGGERED'));
    item.append(top);
    if (r.lastMessage) item.append(el('small', null, r.lastMessage));
    const actions = el('div', 'row');
    if (!r.active) {
      const re = el('button', 'mini-btn', 'Re-arm');
      re.dataset.action = 'al-rearm';
      re.dataset.id = r.id;
      actions.append(re);
    }
    const rm = el('button', 'mini-btn danger', 'Delete');
    rm.dataset.action = 'al-remove';
    rm.dataset.id = r.id;
    actions.append(rm);
    item.append(actions);
    box.append(item);
  }
  if (!data.items.length) box.append(el('div', 'loading', 'No alerts yet.'));
}

async function load() {
  try {
    render(await request('alert_list', {}));
  } catch (err) {
    // Not inside the app.
  }
}

async function add() {
  const type = $('alType').value;
  const raw = $('alValue').value.trim().replace(/,/g, '');
  const payload = { symbol: $('alSymbol').value.trim(), type, interval: $('alInterval').value };
  if (type !== 'signal_flip') {
    const v = Number(raw);
    if (!raw || !Number.isFinite(v)) {
      showToast('Enter a number');
      return;
    }
    payload.value = v;
  }
  try {
    render(await request('alert_add', payload));
    $('alValue').value = '';
    showToast(monitorRunning ? 'Alert created' : 'Alert created. Start Live Monitor to activate it.');
  } catch (err) {
    showToast(err.message);
  }
}

export function handle(action, node) {
  switch (action) {
    case 'al-add': add(); return true;
    case 'al-remove':
      request('alert_remove', { id: node.dataset.id }).then(render).catch((e) => showToast(e.message));
      return true;
    case 'al-rearm':
      request('alert_rearm', { id: node.dataset.id }).then(render).catch((e) => showToast(e.message));
      return true;
    default: return false;
  }
}

export function init() {
  $('alType').addEventListener('change', updateForm);
  updateForm();
}

export function onShow() {
  load();
}
