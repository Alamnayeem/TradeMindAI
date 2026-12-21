import { request } from '../bridge.js';
import { $, el } from '../dom.js';

let busy = false;

function addBubble(cls, text, source) {
  const log = $('chatLog');
  const b = el('div', 'bubble ' + cls);
  if (source) b.append(el('span', 'src', source === 'gemini' ? 'Gemini' : 'Offline (live Binance data)'));
  b.append(document.createTextNode(text));
  log.append(b);
  b.scrollIntoView({ block: 'end' });
  return b;
}

export async function send(text) {
  const question = (text || $('askInput').value).trim();
  if (!question || busy) return;
  busy = true;
  $('askSend').disabled = true;
  $('askInput').value = '';
  addBubble('me', question);
  const wait = addBubble('ai', 'Thinking...');
  try {
    const reply = await request('ask', { text: question });
    wait.remove();
    addBubble('ai', reply.text, reply.source);
  } catch (err) {
    wait.remove();
    addBubble('err', err.message);
  } finally {
    busy = false;
    $('askSend').disabled = false;
  }
}

export function handle(action, node) {
  switch (action) {
    case 'ask-send': send(); return true;
    case 'ask-chip': send(node.dataset.text); return true;
    default: return false;
  }
}

export function init() {
  $('askInput').addEventListener('keydown', (ev) => {
    if (ev.key === 'Enter') {
      ev.preventDefault();
      send();
    }
  });
  addBubble('ai', 'Hi! Ask about a coin, for example "BTC analysis", "ETH price" or "alert BTC above 70000". Type "help" for everything I understand.', 'offline');
}
