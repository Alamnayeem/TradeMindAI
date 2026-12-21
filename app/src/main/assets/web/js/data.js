export const DEFAULT_STATE = {
  version: '2.0.0',
  sdk: 0,
  overlayGranted: false,
  notificationsEnabled: false,
  serviceRunning: false,
  monitorRunning: false,
  settings: {
    buttonSize: 'medium', buttonOpacity: 100, defaultPosition: 'middle_right', theme: 'dark',
    geminiKeySet: false, geminiModel: '', aiMode: 'auto', uploadScreenshots: false,
    notifySignalChange: true, monitorEnabled: false
  }
};

// Feature cards on the Home page. Status text is computed from the current state.
export function featureList(state) {
  const s = state.settings || {};
  const gemini = s.geminiKeySet && s.aiMode === 'auto';
  return [
    { name: 'Screen Analyzer', desc: 'Open a chart, tap the floating button, choose Analyze Screen. One screenshot you approve is read on the phone (OCR) and analyzed with live data.', status: 'Ready', tone: 'live' },
    { name: 'Binance Market Data', desc: 'Live prices, candles and top gainers from Binance public data. No login, no trading.', status: 'Ready', tone: 'live' },
    { name: 'Technical Analysis', desc: 'EMA 20/50/200, RSI, MACD, ATR, volume and support/resistance, calculated on your phone.', status: 'Ready', tone: 'live' },
    { name: 'Multi-Timeframe Engine', desc: 'Combines 5m, 15m, 1h, 4h and 1d into one weighted view.', status: 'Ready', tone: 'live' },
    { name: 'AI Assistant', desc: 'Ask in English or Banglish. Offline answers use live data; a Gemini key adds explanations.', status: gemini ? 'Offline + Gemini' : 'Offline ready', tone: 'live' },
    { name: 'Smart Alerts', desc: 'Price, RSI and signal-change alerts as notifications while Live Monitor runs.', status: 'Ready', tone: 'live' }
  ];
}
