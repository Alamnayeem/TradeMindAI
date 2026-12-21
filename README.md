# TradeMind AI - Phase 2 (live features)

Native Android app (Kotlin) with a local HTML/CSS/JavaScript dashboard in a WebView and a floating
overlay assistant. Package `com.trademind.ai` - minSdk 30 (Android 11) - targetSdk 35 - version 2.0.0.

## What is real in Phase 2
| Feature | How it works |
|---|---|
| Binance Market Data | Public Binance spot endpoints (no key, no login): prices, candles, 24h stats, top gainers. Falls back to `data-api.binance.vision`. |
| Technical Analysis | On the phone: EMA 20/50/200, RSI 14, MACD, ATR, volume spike, swing support/resistance, a score and BULLISH / BEARISH / NEUTRAL bias, ATR based reference levels. |
| Multi-Timeframe Engine | 5m, 15m, 1h, 4h, 1d weighted (higher timeframes count more) with an agreement percentage. |
| Live Monitor | Watchlist (max 10). Prices every 5 s, full analysis every 60 s. Runs inside the floating-assistant service, so its notification is always visible. Signal changes need 2 checks in a row to avoid flicker. |
| Smart Alerts | Price above/below, RSI above/below, signal change. Notifications. Price and RSI alerts fire once (Re-arm button), signal alerts keep watching. Checked only while Live Monitor runs. |
| Screen Analyzer | Floating menu > Analyze Screen. Android's own capture dialog appears every time, ONE frame is taken, the capture stops. Text is read on the phone (ML Kit OCR), the pair (BTCUSDT, BTC/USDT ...) and timeframe are detected, then analyzed with live Binance data. Result shows in a floating card and in "Recent analyses". |
| AI Assistant | Offline: understands price, analysis, support/resistance, indicators, top gainers, "alert BTC above 70000", "alert ETH RSI below 30 on 1h", "watch SOL". Optional Gemini with your own free key for written explanations (and, only if you switch it on, a visual opinion on screenshots). |

Information only - not financial advice. The app never trades, never logs in to an exchange.

## Gemini (optional)
1. Create a free key at Google AI Studio (aistudio.google.com).
2. In the app: Settings > AI Assistant > paste key > Save key.
3. Google renames models often. If you see "model not found", change "Gemini model name" in Settings.
Screenshots are sent to Gemini ONLY if you tick "Send screenshots to Gemini". Offline mode never uses the network for AI.

## Update your GitHub repository (no Android Studio)
1. Unzip the file. On github.com open your repository > **Add file > Upload files**.
2. Drag in everything inside the `TradeMindAI` folder (same as before; files with the same path are replaced). Commit.
3. **Actions** tab > "Android Build" runs automatically > download **TradeMindAI-debug-apk**.
4. Install over the old version (same package name, your settings are kept).
5. If the run is red: download **build-logs-and-reports** and send `build-log.txt`.

## Limits you should know
- Some apps block screenshots (banking, some exchange apps). Then the capture is black and the app says so.
- Android 14+ lets you pick "entire screen" or "single app" in the capture dialog; choose entire screen (or the chart app).
- Alerts and the monitor need internet and only run while the floating assistant is on.
- OCR needs the pair name visible on screen (e.g. BTCUSDT or BTC/USDT).
- Binance can be blocked on some networks; the app then shows "No internet connection (or Binance is blocked...)".
- Indicators describe the chart, they do not predict the future.

## Project layout
- `overlay/` floating window, menu, result card, foreground service
- `market/` Binance data - `analysis/` indicators, analyzer, multi-timeframe - `ai/` intent parser, offline assistant, Gemini, router
- `monitoring/` Live Monitor, alert rules, notifications - `database/` watchlist/alerts/history (JSON in private storage)
- `screen/` screenshot capture + OCR parsing - `core/` engine wiring, notifications, error messages
- `ui/` WebView controller + request router - `assets/web/` dashboard (modules in `js/` and `js/pages/`)

## Privacy and security
- WebView serves only bundled files, blocks every other URL, has network loads blocked; all network calls happen in Kotlin.
- JavaScript can call one native method with a fixed list of action names; inputs are validated in Kotlin.
- The Gemini key lives only in the app's private storage (backups disabled), is sent only to Google, and is never sent back to the dashboard.
- No analytics, no ads, no background screen capture.

## Verification status
Done before delivery: the whole Kotlin source was type-checked with the Kotlin 2.0.21 compiler against the Android API 35 jar
(androidx / ML Kit were stubbed), 47 JVM unit tests pass (indicators, analyzer, multi-timeframe, symbol handling, intent parser,
chart-text parser, settings validation, overlay maths), and the dashboard passed a 33-step scripted browser test with a fake Android bridge.
NOT yet done: the Gradle build with the real libraries, and all on-device behaviour (overlay, capture dialog, OCR, notifications, live Binance calls).
Device checklist: analysis in Market tab / Ask AI replies / watchlist shows live price / alert notification arrives /
Analyze Screen shows the dialog and a result card / Gemini key saved and used / Stop removes everything.
