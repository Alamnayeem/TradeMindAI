package com.trademind.ai.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.trademind.ai.R

/** Builds the compact expanded menu shown next to the floating button. */
class FloatingMenuController(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onComingSoon(featureName: String)
        fun onOpenSettings()
        fun onCollapse()
        fun onStopAssistant()
    }

    // Must be declared before [view] because buildMenu() uses it.
    private val density: Float = context.resources.displayMetrics.density

    val view: LinearLayout = buildMenu()

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private fun buildMenu(): LinearLayout {
        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(dp(12), dp(10), dp(12), dp(10))
        panel.background = GradientDrawable().apply {
            setColor(Color.parseColor("#F2101828"))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.parseColor("#6600E5FF"))
        }

        panel.addView(buildHeader())
        panel.addView(row(R.drawable.ic_scan, "Analyze Screen", true, CYAN) { listener.onComingSoon("Analyze Screen") })
        panel.addView(row(R.drawable.ic_chat, "Ask AI", true, CYAN) { listener.onComingSoon("Ask AI") })
        panel.addView(row(R.drawable.ic_monitor, "Live Monitor", true, CYAN) { listener.onComingSoon("Live Monitor") })
        panel.addView(row(R.drawable.ic_settings, "Settings", false, CYAN) { listener.onOpenSettings() })
        panel.addView(buildDivider())
        panel.addView(row(R.drawable.ic_power, "Stop Assistant", false, STOP_RED) { listener.onStopAssistant() })
        return panel
    }

    private fun buildHeader(): View {
        val header = LinearLayout(context)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dp(4), 0, 0, dp(6))

        val title = TextView(context)
        title.text = "TradeMind AI"
        title.setTextColor(CYAN)
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        title.typeface = android.graphics.Typeface.DEFAULT_BOLD
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val close = ImageView(context)
        close.setImageResource(R.drawable.ic_close)
        close.setColorFilter(Color.WHITE)
        close.contentDescription = "Minimize menu"
        close.setPadding(dp(6), dp(6), dp(6), dp(6))
        close.isClickable = true
        close.isFocusable = true
        close.setOnClickListener { listener.onCollapse() }
        header.addView(close, LinearLayout.LayoutParams(dp(32), dp(32)))
        return header
    }

    private fun buildDivider(): View {
        val divider = View(context)
        divider.setBackgroundColor(Color.parseColor("#22FFFFFF"))
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        lp.topMargin = dp(4)
        lp.bottomMargin = dp(4)
        divider.layoutParams = lp
        return divider
    }

    private fun row(iconRes: Int, label: String, comingSoon: Boolean, tint: Int, onClick: () -> Unit): View {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(8), dp(10), dp(8), dp(10))
        val mask = GradientDrawable()
        mask.setColor(Color.WHITE)
        mask.cornerRadius = dp(10).toFloat()
        row.background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#3300E5FF")), null, mask)
        row.isClickable = true
        row.isFocusable = true
        row.setOnClickListener { onClick() }

        val icon = ImageView(context)
        icon.setImageResource(iconRes)
        icon.setColorFilter(tint)
        row.addView(icon, LinearLayout.LayoutParams(dp(22), dp(22)))

        val text = TextView(context)
        text.text = label
        text.setTextColor(if (tint == STOP_RED) tint else Color.WHITE)
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        val textLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        textLp.leftMargin = dp(12)
        row.addView(text, textLp)

        if (comingSoon) {
            val badge = TextView(context)
            badge.text = "Coming Soon"
            badge.setTextColor(Color.parseColor("#D1C4E9"))
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            badge.setPadding(dp(8), dp(3), dp(8), dp(3))
            badge.background = GradientDrawable().apply {
                setColor(Color.parseColor("#337C4DFF"))
                cornerRadius = dp(10).toFloat()
            }
            row.addView(badge, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        return row
    }

    private companion object {
        val CYAN: Int = Color.parseColor("#00E5FF")
        val STOP_RED: Int = Color.parseColor("#FF6B6B")
    }
}
