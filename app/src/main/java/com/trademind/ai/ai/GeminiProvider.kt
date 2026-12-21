package com.trademind.ai.ai

import android.util.Base64
import com.trademind.ai.settings.SettingsRepository
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GeminiException(message: String) : Exception(message)

/**
 * Optional online AI using the user's own Gemini API key. The key is sent only in the
 * x-goog-api-key header to generativelanguage.googleapis.com.
 */
class GeminiProvider(private val settings: SettingsRepository) : AIProvider {

    override val name: String = "gemini"

    override fun ask(prompt: String): String = askWith(DEFAULT_SYSTEM, prompt, null)

    /** [jpeg] is an optional screenshot; only pass it when the user allowed screenshot upload. */
    fun askWith(system: String, prompt: String, jpeg: ByteArray?): String {
        val key = settings.geminiKey
        if (key.isBlank()) throw GeminiException("No Gemini API key set. Add one in Settings.")
        val model = settings.geminiModel

        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (jpeg != null) {
            parts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject().put("mimeType", "image/jpeg").put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP))
                )
            )
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", JSONObject().put("temperature", 0.4).put("maxOutputTokens", 900))

        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 45000
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw GeminiException(errorText(code, text))
            return parseReply(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun errorText(code: Int, body: String): String {
        val detail = try {
            JSONObject(body).optJSONObject("error")?.optString("message") ?: ""
        } catch (e: JSONException) {
            ""
        }
        val hint = when (code) {
            400 -> " Check the API key in Settings."
            403 -> " The key was rejected."
            404 -> " The model name may have changed. Update it in Settings."
            429 -> " Free quota reached. Try again later."
            else -> ""
        }
        return "Gemini HTTP $code: " + detail.take(140) + hint
    }

    private fun parseReply(text: String): String {
        val root = JSONObject(text)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val reason = root.optJSONObject("promptFeedback")?.optString("blockReason") ?: ""
            throw GeminiException(if (reason.isBlank()) "Gemini returned no answer." else "Gemini blocked the request ($reason).")
        }
        val partsArr = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
        val sb = StringBuilder()
        if (partsArr != null) {
            for (i in 0 until partsArr.length()) sb.append(partsArr.getJSONObject(i).optString("text"))
        }
        val out = sb.toString().trim()
        if (out.isEmpty()) throw GeminiException("Gemini returned an empty answer.")
        return out
    }

    companion object {
        const val DEFAULT_SYSTEM = "You are TradeMind AI, a concise crypto market assistant inside an Android app. " +
            "Use the Binance data and indicator analysis in the message when present and never invent prices or numbers. " +
            "Explain in simple words, mention risks, and say this is information only, not financial advice. " +
            "Reply in the same language the user writes (Bangla, Banglish or English). Keep it under 200 words."
    }
}
