package com.trademind.ai.screen

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.trademind.ai.ai.GeminiProvider
import com.trademind.ai.analysis.MultiTimeframeEngine
import com.trademind.ai.core.Engine
import com.trademind.ai.core.friendlyMessage
import com.trademind.ai.database.HistoryEntry
import com.trademind.ai.market.MarketDataException
import com.trademind.ai.market.Symbols
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * "Analyze Screen": reads the text of one screenshot on the device (ML Kit OCR), finds the
 * Binance pair and timeframe on screen, then analyzes that pair with live Binance data.
 * The screenshot only leaves the phone if the user switched on "Send screenshots to Gemini".
 */
class ScreenAnalyzer(private val engine: Engine) {

    /** Blocking; call from a background thread. Always returns text for the result card. */
    fun analyze(bitmap: Bitmap): String {
        if (isMostlyBlack(bitmap)) {
            return "The screenshot is black. Some apps (banking, some exchange apps) block screenshots for security. " +
                "Try a chart in a browser or in an app that allows screenshots."
        }
        val text = try {
            readText(bitmap)
        } catch (e: Exception) {
            ""
        }
        val detected = ChartTextParser.parse(text)

        var symbol: String? = null
        try {
            for (base in detected.baseCandidates.take(4)) {
                val pair = Symbols.toPair(base) ?: continue
                try {
                    engine.market.getPrice(pair)
                    symbol = pair
                    break
                } catch (e: MarketDataException) {
                    if (e.httpCode != 400) throw e
                }
            }
        } catch (e: Exception) {
            return "Could not check the pair on Binance: " + friendlyMessage(e)
        }

        val sb = StringBuilder()
        var geminiContext = ""
        if (symbol != null) {
            val interval = detected.interval
            sb.append("Detected: ").append(symbol)
            sb.append(if (interval != null) " ($interval)\n\n" else " (timeframe not visible, showing all timeframes)\n\n")
            try {
                val intervals = if (interval != null && interval !in MultiTimeframeEngine.DEFAULT_INTERVALS && Symbols.isInterval(interval)) {
                    (MultiTimeframeEngine.DEFAULT_INTERVALS + interval)
                } else {
                    MultiTimeframeEngine.DEFAULT_INTERVALS
                }
                val mtf = engine.mtf.run(symbol, intervals)
                val focus = if (interval != null) mtf.result(interval) else null
                if (focus != null) sb.append(focus.summary()).append("\n\n")
                sb.append(mtf.summary())
                geminiContext = mtf.summary()
                engine.history.save(
                    HistoryEntry(symbol, interval ?: "multi", mtf.bias, "Screen analysis\n" + mtf.summary(), System.currentTimeMillis())
                )
            } catch (e: Exception) {
                sb.append("Analysis failed: ").append(friendlyMessage(e))
            }
        } else {
            sb.append("I could not find a Binance USDT pair on the screen.\n")
                .append("Open the chart so the pair name (for example BTCUSDT or BTC/USDT) is visible and try again.")
        }

        if (engine.settings.geminiEnabled() && engine.settings.uploadScreenshots) {
            try {
                val prompt = if (geminiContext.isNotEmpty()) {
                    "Look at this chart screenshot. Describe the visible price structure (trend, key levels, patterns) " +
                        "and compare it with this indicator analysis from Binance data:\n$geminiContext"
                } else {
                    "Look at this chart screenshot and describe the visible price structure (trend, key levels, patterns). " +
                        "I could not read the coin name from it."
                }
                val reply = engine.gemini.askWith(GeminiProvider.DEFAULT_SYSTEM, prompt, toJpeg(bitmap))
                sb.append("\n\nAI view (Gemini):\n").append(reply)
            } catch (e: Exception) {
                sb.append("\n\n(Gemini unavailable: ").append(friendlyMessage(e)).append(")")
            }
        }
        return sb.toString().trim()
    }

    private fun readText(bitmap: Bitmap): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0)), 25, TimeUnit.SECONDS)
            return result.text
        } finally {
            recognizer.close()
        }
    }

    private fun toJpeg(bitmap: Bitmap): ByteArray {
        val longest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (longest > 1280) {
            val f = 1280f / longest
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).toInt(), (bitmap.height * f).toInt(), true)
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        if (scaled !== bitmap) scaled.recycle()
        return out.toByteArray()
    }

    /** True when a coarse pixel grid is (almost) all black, which is what a blocked screenshot looks like. */
    private fun isMostlyBlack(bitmap: Bitmap): Boolean {
        var dark = 0
        var total = 0
        val stepX = maxOf(1, bitmap.width / 24)
        val stepY = maxOf(1, bitmap.height / 24)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val sum = ((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)
                if (sum < 24) dark++
                total++
                x += stepX
            }
            y += stepY
        }
        return total > 0 && dark * 100 / total >= 99
    }
}
