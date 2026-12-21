package com.trademind.ai.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.trademind.ai.R
import com.trademind.ai.settings.SettingsRepository

/**
 * Owns the single floating window (button + expandable menu) drawn with WindowManager.
 *
 * - One window only: [show] is idempotent.
 * - The window is WRAP_CONTENT, so touches outside the button/menu reach the app underneath.
 * - A tap outside the menu collapses it (FLAG_WATCH_OUTSIDE_TOUCH).
 * - Dragging never triggers a click (touch-slop check).
 */
class FloatingWindowManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val menuListener: FloatingMenuController.Listener
) {

    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density: Float = context.resources.displayMetrics.density
    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    private var root: LinearLayout? = null
    private var bubble: FrameLayout? = null
    private var bubbleIcon: ImageView? = null
    private var menuController: FloatingMenuController? = null
    private var params: WindowManager.LayoutParams? = null

    private var expanded = false
    private var anchoredEnd = false
    private var anchoredBottom = false
    private var lastPosition: String? = null

    // Drag state
    private var dragging = false
    private var startX = 0
    private var startY = 0
    private var downRawX = 0f
    private var downRawY = 0f

    val isShown: Boolean get() = root != null

    private fun dp(value: Int): Int = (value * density + 0.5f).toInt()

    private fun bubbleSizePx(): Int = dp(settings.buttonSizeDp())

    /** Adds the floating window. Returns false if Android refused (e.g. permission revoked). */
    fun show(): Boolean {
        if (root != null) {
            applySettings()
            return true
        }

        val size = bubbleSizePx()
        val frame = createBubble(size)

        val menu = FloatingMenuController(context, object : FloatingMenuController.Listener {
            override fun onAnalyzeScreen() {
                collapse(animated = false)
                menuListener.onAnalyzeScreen()
            }
            override fun onOpenPage(page: String) {
                collapse(animated = false)
                menuListener.onOpenPage(page)
            }
            override fun onCollapse() = collapse(animated = true)
            override fun onStopAssistant() = menuListener.onStopAssistant()
        })
        menu.view.visibility = View.GONE

        val rootView = LinearLayout(context)
        rootView.orientation = LinearLayout.VERTICAL
        rootView.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                collapse(animated = true)
            }
            false
        }

        root = rootView
        bubble = frame
        menuController = menu
        arrange(bubbleFirst = true)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        val position = OverlayMath.defaultPosition(
            settings.defaultPosition, screenBounds(), size, size, dp(8)
        )
        lp.x = position.first
        lp.y = position.second
        params = lp
        lastPosition = settings.defaultPosition

        try {
            windowManager.addView(rootView, lp)
        } catch (e: Exception) {
            root = null
            bubble = null
            bubbleIcon = null
            menuController = null
            params = null
            return false
        }

        applySettings()
        frame.scaleX = 0f
        frame.scaleY = 0f
        frame.animate().scaleX(1f).scaleY(1f).setDuration(240)
            .setInterpolator(OvershootInterpolator()).start()
        return true
    }

    /** Re-applies size, opacity and (if it changed) default position. */
    fun applySettings() {
        val frame = bubble ?: return
        val lp = params ?: return
        collapse(animated = false)

        val size = bubbleSizePx()
        val frameLp = LinearLayout.LayoutParams(size, size)
        frameLp.gravity = Gravity.START
        frame.layoutParams = frameLp
        bubbleIcon?.setPadding(size / 5, size / 5, size / 5, size / 5)
        frame.alpha = settings.buttonOpacity / 100f

        if (lastPosition != settings.defaultPosition) {
            val position = OverlayMath.defaultPosition(
                settings.defaultPosition, screenBounds(), size, size, dp(8)
            )
            lp.x = position.first
            lp.y = position.second
            lastPosition = settings.defaultPosition
        } else {
            clampToScreen(size, size)
        }
        updateLayoutSafe()
    }

    /** Hides or shows the floating button without removing it (used while a screenshot is taken). */
    fun setVisible(visible: Boolean) {
        val rootView = root ?: return
        if (!visible) collapse(animated = false)
        rootView.visibility = if (visible) View.VISIBLE else View.INVISIBLE
    }

    /** Removes the window. Safe to call repeatedly. */
    fun destroy() {
        val rootView = root ?: return
        bubble?.animate()?.cancel()
        menuController?.view?.animate()?.cancel()
        try {
            windowManager.removeViewImmediate(rootView)
        } catch (e: IllegalArgumentException) {
            // Window was already removed by the system.
        }
        root = null
        bubble = null
        bubbleIcon = null
        menuController = null
        params = null
        expanded = false
    }

    // ---------------------------------------------------------------- bubble

    private fun createBubble(sizePx: Int): FrameLayout {
        val frame = FrameLayout(context)
        val background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor("#00B8D4"), Color.parseColor("#7C4DFF"))
        )
        background.shape = GradientDrawable.OVAL
        background.setStroke(dp(2), Color.parseColor("#9900E5FF"))
        frame.background = background
        frame.contentDescription = "TradeMind AI assistant"
        frame.isClickable = true

        val icon = ImageView(context)
        icon.setImageResource(R.drawable.ic_logo)
        icon.setPadding(sizePx / 5, sizePx / 5, sizePx / 5, sizePx / 5)
        frame.addView(icon, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        bubbleIcon = icon

        frame.setOnClickListener {
            if (expanded) collapse(animated = true) else expand()
        }
        frame.setOnTouchListener { view, event -> onBubbleTouch(view, event) }
        return frame
    }

    private fun onBubbleTouch(view: View, event: MotionEvent): Boolean {
        val lp = params ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = lp.x
                startY = lp.y
                downRawX = event.rawX
                downRawY = event.rawY
                dragging = false
                view.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && OverlayMath.exceedsSlop(dx, dy, touchSlop)) {
                    dragging = true
                    if (expanded) {
                        // Close the menu immediately and continue the drag from the bubble.
                        collapse(animated = false)
                        startX = lp.x
                        startY = lp.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        return true
                    }
                }
                if (dragging) {
                    lp.x = startX + dx.toInt()
                    lp.y = startY + dy.toInt()
                    clampToScreen()
                    updateLayoutSafe()
                }
            }
            MotionEvent.ACTION_UP -> {
                view.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                if (!dragging) view.performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                view.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
            }
        }
        return true
    }

    // ------------------------------------------------------------------ menu

    private fun expand() {
        val rootView = root ?: return
        val lp = params ?: return
        val menuView = menuController?.view ?: return
        if (expanded) return

        val bounds = screenBounds()
        val size = bubbleSizePx()
        // Grow the menu toward the side of the screen that has more room.
        anchoredEnd = lp.x + size / 2 > (bounds.left + bounds.right) / 2
        anchoredBottom = lp.y + size / 2 > (bounds.top + bounds.bottom) / 2
        expanded = true

        arrange(bubbleFirst = !anchoredBottom)
        menuView.animate().cancel()
        menuView.alpha = 0f
        menuView.translationY = if (anchoredBottom) dp(8).toFloat() else -dp(8).toFloat()
        menuView.visibility = View.VISIBLE
        menuView.animate().alpha(1f).translationY(0f).setDuration(160).start()

        // Once the window has its new size, shift it so the bubble stays where it was.
        rootView.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (rootView.viewTreeObserver.isAlive) {
                    rootView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                }
                if (!expanded || root !== rootView) return
                if (anchoredEnd) lp.x -= (rootView.width - size)
                if (anchoredBottom) lp.y -= (rootView.height - size)
                clampToScreen()
                updateLayoutSafe()
            }
        })
        updateLayoutSafe()
    }

    private fun collapse(animated: Boolean) {
        if (!expanded) return
        val rootView = root ?: return
        val lp = params ?: return
        val menuView = menuController?.view ?: return
        expanded = false

        val size = bubbleSizePx()
        // Where the bubble currently is on screen.
        val bubbleX = lp.x + if (anchoredEnd) rootView.width - size else 0
        val bubbleY = lp.y + if (anchoredBottom) rootView.height - size else 0

        val finish = {
            if (!expanded && root === rootView) {
                menuView.visibility = View.GONE
                anchoredEnd = false
                anchoredBottom = false
                arrange(bubbleFirst = true)
                lp.x = bubbleX
                lp.y = bubbleY
                clampToScreen(size, size)
                updateLayoutSafe()
            }
        }

        menuView.animate().cancel()
        if (animated) {
            menuView.animate().alpha(0f).setDuration(120).withEndAction { finish() }.start()
        } else {
            finish()
        }
    }

    /** Orders bubble and menu inside the root, aligned to the anchored side. */
    private fun arrange(bubbleFirst: Boolean) {
        val rootView = root ?: return
        val frame = bubble ?: return
        val menuView = menuController?.view ?: return
        val side = if (anchoredEnd) Gravity.END else Gravity.START
        val size = bubbleSizePx()

        rootView.removeAllViews()

        val frameLp = LinearLayout.LayoutParams(size, size)
        frameLp.gravity = side
        frame.layoutParams = frameLp

        val menuLp = LinearLayout.LayoutParams(dp(MENU_WIDTH_DP), LinearLayout.LayoutParams.WRAP_CONTENT)
        menuLp.gravity = side
        if (bubbleFirst) menuLp.topMargin = dp(8) else menuLp.bottomMargin = dp(8)
        menuView.layoutParams = menuLp

        if (bubbleFirst) {
            rootView.addView(frame)
            rootView.addView(menuView)
        } else {
            rootView.addView(menuView)
            rootView.addView(frame)
        }
    }

    // --------------------------------------------------------------- helpers

    private fun clampToScreen(width: Int = root?.width ?: 0, height: Int = root?.height ?: 0) {
        val lp = params ?: return
        val bounds = screenBounds()
        val w = if (width > 0) width else bubbleSizePx()
        val h = if (height > 0) height else bubbleSizePx()
        lp.x = OverlayMath.clamp(lp.x, bounds.left, bounds.right - w)
        lp.y = OverlayMath.clamp(lp.y, bounds.top, bounds.bottom - h)
    }

    private fun updateLayoutSafe() {
        val rootView = root ?: return
        try {
            windowManager.updateViewLayout(rootView, params)
        } catch (e: IllegalArgumentException) {
            // Window no longer attached.
        }
    }

    /** Usable screen area, excluding status/navigation bars and display cutouts. */
    private fun screenBounds(): ScreenBounds {
        val metrics = windowManager.currentWindowMetrics
        val area = metrics.bounds
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val top = maxOf(insets.top, statusBarHeight())
        return ScreenBounds(
            area.left + insets.left,
            area.top + top,
            area.right - insets.right,
            area.bottom - insets.bottom
        )
    }

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else 0
    }

    private companion object {
        const val MENU_WIDTH_DP = 224
    }
}
