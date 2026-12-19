// Static content. Statuses are honest: nothing below is implemented in Phase 1.

export const FEATURES = [
  { name: 'Screen Analyzer', desc: 'Read a chart from your screen, only when you ask and only with your permission.', status: 'Not implemented yet' },
  { name: 'Binance Market Data', desc: 'Read-only public market data. No login, no trading.', status: 'Not implemented yet' },
  { name: 'Technical Analysis', desc: 'Indicators and levels calculated on your device.', status: 'Not implemented yet' },
  { name: 'Multi-Timeframe Engine', desc: 'Compare the same market across several timeframes.', status: 'Not implemented yet' },
  { name: 'AI Assistant', desc: 'Ask questions about what you see. Opt-in only.', status: 'Not implemented yet' },
  { name: 'Smart Alerts', desc: 'Get notified when conditions you choose are met.', status: 'Not implemented yet' }
];

export const DEFAULT_STATE = {
  version: '1.0.0',
  sdk: 0,
  overlayGranted: false,
  notificationsEnabled: false,
  serviceRunning: false,
  settings: { buttonSize: 'medium', buttonOpacity: 100, defaultPosition: 'middle_right', theme: 'dark' }
};
