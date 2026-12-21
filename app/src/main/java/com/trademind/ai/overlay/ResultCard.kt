package com.trademind.ai.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.trademind.ai.R

/** A floating card (a second overlay window) that shows text results such as a screen analysis. */
class ResultCard(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density

    private var root: LinearLayout? = null
    private var titleView: TextView? = null
    private var bodyView: TextView? = null

    val isShowing: Boolean get() = root != null

    private fun dp(v: Int): Int = (v * density + 0.5f).toInt()

    /** Shows the card, or updates it when it is already visible. Returns false if Android refused. */
    fun show(title: String, message: String): Boolean {
        if (root != null) {
            titleView?.text = title
            bodyView?.text = message
            return true
        }
        val bounds = windowManager.currentWindowMetrics.bounds

        val card = LinearLayout(context)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(12), dp(16), dp(16))
        val background = GradientDrawable()
        background.setColor(Color.parseColor("#F5101828"))
        background.cornerRadius = dp(20).toFloat()
        background.setStroke(dp(1), Color.parseColor("#8800E5FF"))
        card.background = background

        val header = LinearLayout(context)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val titleText = TextView(context)
        titleText.text = title
        titleText.setTextColor(Color.parseColor("#00E5FF"))
        titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        titleText.typeface = Typeface.DEFAULT_BOLD
        header.addView(titleText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val close = ImageView(context)
        close.setImageResource(R.drawable.ic_close)
        close.setColorFilter(Color.WHITE)
        close.contentDescription = "Close"
        close.setPadding(dp(6), dp(6), dp(6), dp(6))
        close.setOnClickListener { dismiss() }
        header.addView(close, LinearLayout.LayoutParams(dp(36), dp(36)))
        card.addView(header)

        val bodyText = TextView(context)
        bodyText.text = message
        bodyText.setTextColor(Color.WHITE)
        bodyText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        bodyText.typeface = Typeface.MONOSPACE
        bodyText.setPadding(0, dp(8), 0, 0)

        val scroll = MaxHeightScrollView(context, (bounds.height() * 0.55f).toInt())
        scroll.addView(bodyText)
        card.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        val params = WindowManager.LayoutParams(
            (bounds.width() * 0.94f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.CENTER

        return try {
            windowManager.addView(card, params)
            root = card
            titleView = titleText
            bodyView = bodyText
            true
        } catch (e: Exception) {
            false
        }
    }

    fun dismiss() {
        val card = root ?: return
        try {
            windowManager.removeViewImmediate(card)
        } catch (e: IllegalArgumentException) {
            // Already removed by the system.
        }
        root = null
        titleView = null
        bodyView = null
    }

    private class MaxHeightScrollView(context: Context, private val maxPx: Int) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST))
        }
    }
}
