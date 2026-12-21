import { request } from '../bridge.js';
import { $, el, clear, fmt, biasClass, signed } from '../dom.js';
import { showToast } from '../render.js';

function kv(label, value) {
  const d = el('div');
  d.append(el('small', null, label), document.createTextNode(value));
  return d;
}

function levelsLine(label, arr) {
  const p = el('p', 'levels');
  p.append(document.createTextNode(label + ': '));
  p.append(el('b', null, arr && arr.length ? arr.map(fmt).join(' / ') : 'none found'));
  return p;
}

export function renderAnalysis(box, d) {
  const card = el('div', 'card result');
  const h = el('h3');
  h.append(el('span', null, d.symbol + ' \u00b7 ' + d.interval), el('span', 'tag ' + biasClass(d.bias), d.bias));
  card.append(h);
  card.append(el('div', 'big-price', fmt(d.price)));
  const bar = el('progress');
  bar.max = 100;
  bar.value = d.strength;
  card.append(bar);
  card.append(el('small', 'levels', 'Score ' + signed(d.score) + ' \u00b7 strength ' + d.strength + '%'));
  const grid = el('div', 'kv');
  grid.append(
    kv('RSI (14)', d.rsi === null ? '-' : Number(d.rsi).toFixed(1)),
    kv('MACD histogram', d.macdHistogram === null ? '-' : signed(d.macdHistogram, 4)),
    kv('EMA 20', fmt(d.ema20)), kv('EMA 50', fmt(d.ema50)),
    kv('EMA 200', fmt(d.ema200)), kv('ATR (14)', fmt(d.atr))
  );
  card.append(grid);
  card.append(levelsLine('Resistance', d.resistances), levelsLine('Support', d.supports));
  if (d.signals && d.signals.length) {
    const ul = el('ul', 'signals');
    for (const s of d.signals) ul.append(el('li', null, s));
    card.append(ul);
  }
  if (d.invalidation !== null && d.targets && d.targets.length) {
    card.append(el('p', 'levels', 'Reference levels (ATR based): invalidation ' + fmt(d.invalidation) +
      ', targets ' + d.targets.map(fmt).join(' / ')));
  }
  card.append(el('p', 'disclaimer', 'Information only, not financial advice.'));
  box.append(card);
}

export function renderMtf(box, d) {
  const card = el('div', 'card result');
  const h = el('h3');
  h.append(el('span', null, d.symbol + ' \u00b7 multi-timeframe'), el('span', 'tag ' + biasClass(d.bias), d.bias));
  card.append(h);
  const first = d.timeframes[d.timeframes.length - 1];
  if (first) card.append(el('div', 'big-price', fmt(first.price)));
  card.append(el('small', 'levels', 'Overall score ' + signed(d.score) + ' \u00b7 ' + d.alignment + '% of timeframes agree'));

  const table = el('table', 'tf');
  const head = el('tr');
  for (const t of ['TF', 'Bias', 'Score', 'RSI']) head.append(el('th', null, t));
  table.append(head);
  for (const r of d.timeframes) {
    const tr = el('tr');
    tr.append(el('td', null, r.interval), el('td', biasClass(r.bias), r.bias), el('td', null, signed(r.score)),
      el('td', null, r.rsi === null ? '-' : Number(r.rsi).toFixed(0)));
    table.append(tr);
  }
  card.append(table);
  const ref = d.timeframes.find((t) => t.interval === '1h') || d.timeframes[0];
  if (ref) card.append(levelsLine('Resistance (' + ref.interval + ')', ref.resistances), levelsLine('Support (' + ref.interval + ')', ref.supports));
  if (d.failed && d.failed.length) card.append(el('p', 'disclaimer', 'Could not load: ' + d.failed.join(', ')));
  card.append(el('p', 'disclaimer', 'Information only, not financial advice.'));
  box.append(card);
}

async function run(kind) {
  const symbol = $('mkSymbol').value.trim();
  const interval = $('mkInterval').value;
  const box = $('mkResult');
  clear(box);
  if (!symbol) {
    showToast('Enter a coin, for example BTC');
    return;
  }
  box.append(el('div', 'loading', 'Loading live Binance data...'));
  try {
    const data = await request(kind, { symbol, interval });
    clear(box);
    if (kind === 'mtf') renderMtf(box, data);
    else renderAnalysis(box, data);
    loadHistory();
  } catch (err) {
    clear(box);
    box.append(el('div', 'bubble err', err.message));
  }
}

async function loadGainers() {
  const box = $('gainers');
  clear(box);
  box.append(el('div', 'loading', 'Loading...'));
  try {
    const data = await request('top_gainers', {});
    clear(box);
    for (const g of data.items) {
      const row = el('div', 'item tappable');
      row.dataset.action = 'mk-pick';
      row.dataset.symbol = g.symbol.replace(/USDT$/, '');
      const top = el('div', 'row');
      top.append(el('b', null, g.symbol), el('span', 'bull', signed(g.changePercent, 2) + '%'));
      row.append(top, el('small', null, g.priceText + ' USDT'));
      box.append(row);
    }
    if (!data.items.length) box.append(el('div', 'loading', 'No coins matched.'));
  } catch (err) {
    clear(box);
    box.append(el('div', 'bubble err', err.message));
  }
}

export async function loadHistory() {
  const box = $('mkHistory');
  try {
    const data = await request('history', {});
    clear(box);
    for (const h of data.items) {
      const d = el('details', 'item');
      const s = el('summary');
      s.append(document.createTextNode(h.symbol + ' \u00b7 ' + h.interval + ' \u00b7 '), el('span', biasClass(h.bias), h.bias));
      d.append(s, el('p', null, new Date(h.time).toLocaleString()), el('p', 'levels', h.summary));
      box.append(d);
    }
    if (!data.items.length) box.append(el('div', 'loading', 'Nothing yet. Run an analysis above.'));
  } catch (err) {
    // History is optional; ignore errors (for example when not inside the app).
  }
}

export function handle(action, node) {
  switch (action) {
    case 'mk-analyze': run('analyze'); return true;
    case 'mk-mtf': run('mtf'); return true;
    case 'mk-gainers': loadGainers(); return true;
    case 'mk-pick':
      $('mkSymbol').value = node.dataset.symbol;
      window.scrollTo(0, 0);
      return true;
    default: return false;
  }
}

export function onShow() {
  loadHistory();
}
