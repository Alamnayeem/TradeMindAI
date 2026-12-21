import { request } from '../bridge.js';
import { $, el, clear, biasClass, signed } from '../dom.js';
import { showToast } from '../render.js';

let watch = [];
let snap = { running: false, items: [] };
let running = false;

function ageText(ms) {
  if (!ms) return 'waiting for data...';
  const s = Math.max(0, Math.round((Date.now() - ms) / 1000));
  return s < 5 ? 'updated just now' : 'updated ' + s + 's ago';
}

function render() {
  $('monPill').textContent = running ? 'ON' : 'OFF';
  $('monPill').className = 'pill ' + (running ? 'on' : 'off');
  $('monStart').disabled = running;
  $('monStop').disabled = !running;
  $('monError').textContent = snap.error ? 'Last problem: ' + snap.error : (running ? ageText(snap.updatedAt) : '');

  const box = $('monList');
  clear(box);
  for (const w of watch) {
    const live = (snap.items || []).find((i) => i.symbol === w.symbol && i.interval === w.interval) || {};
    const item = el('div', 'item');
    const top = el('div', 'row');
    top.append(el('b', null, w.symbol + ' \u00b7 ' + w.interval));
    const rm = el('button', 'mini-btn danger', 'Remove');
    rm.dataset.action = 'mon-remove';
    rm.dataset.symbol = w.symbol;
    rm.dataset.interval = w.interval;
    top.append(rm);
    item.append(top);
    const line = el('div', 'row');
    line.append(el('span', null, live.priceText ? live.priceText + ' USDT' : (running ? 'loading...' : 'monitor is off')));
    if (live.bias) line.append(el('span', 'tag ' + biasClass(live.bias), live.bias + ' ' + signed(live.score)));
    item.append(line);
    if (live.rsi !== undefined && live.rsi !== null) item.append(el('small', null, 'RSI ' + Number(live.rsi).toFixed(1)));
    box.append(item);
  }
  if (!watch.length) box.append(el('div', 'loading', 'No coins yet. Add one above.'));
}

async function loadWatch() {
  try {
    const data = await request('watch_list', {});
    watch = data.items;
    const s = await request('monitor_snapshot', {});
    snap = s;
    running = !!s.running;
  } catch (err) {
    // Not inside the app, or no data yet.
  }
  render();
}

async function add() {
  const symbol = $('monSymbol').value.trim();
  if (!symbol) {
    showToast('Enter a coin, for example ETH');
    return;
  }
  try {
    const data = await request('watch_add', { symbol, interval: $('monInterval').value });
    watch = data.items;
    $('monSymbol').value = '';
    render();
    showToast('Added to watchlist');
  } catch (err) {
    showToast(err.message);
  }
}

async function setMonitor(enabled) {
  try {
    const data = await request('monitor_set', { enabled });
    running = !!data.running;
    render();
    showToast(enabled ? 'Live Monitor started' : 'Live Monitor stopped');
  } catch (err) {
    showToast(err.message);
  }
}

export function handle(action, node) {
  switch (action) {
    case 'mon-add': add(); return true;
    case 'mon-start': setMonitor(true); return true;
    case 'mon-stop': setMonitor(false); return true;
    case 'mon-remove':
      request('watch_remove', { symbol: node.dataset.symbol, interval: node.dataset.interval })
        .then((data) => { watch = data.items; render(); })
        .catch((err) => showToast(err.message));
      return true;
    default: return false;
  }
}

export function onMonitor(s) {
  snap = s;
  running = !!s.running;
  render();
}

export function onState(state) {
  running = !!state.monitorRunning;
  render();
}

export function onShow() {
  loadWatch();
}
