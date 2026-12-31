package com.vendsar.venos.navigation

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowInsets
import kotlin.math.abs
import kotlin.math.roundToInt
import com.vendsar.venos.NavigationService
import com.vendsar.venos.R
import com.vendsar.venos.SystemNavigationAction

internal class NavigationEdges(private val service: NavigationService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val views = mutableListOf<View>()

    private var homeOnly = false
    private var gestureBar = false
    private var displayedZones = emptyList<NavigationZone>()
    private var panelBackHandler: ((Float?, Boolean) -> Unit)? = null

    fun readyCount() = views.count { it.isAttachedToWindow && it.isShown && it.width > 0 && it.height > 0 }

    fun installedCount() = views.size

    fun status(): String = service.getString(R.string.nav_zones_ready, readyCount(), displayedZones.size)

    fun show(
        homeOnly: Boolean = false,
        panelOnly: Boolean = false,
        onPanelBack: ((Float?, Boolean) -> Unit)? = null,
    ): Boolean {
        val gestureBar = gestureBarEnabled()
        val screen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windows.currentWindowMetrics.bounds.run { Point(width(), height()) }
        } else Point().also(windows.defaultDisplay::getRealSize)
        val native = if (gestureBar) android.graphics.Insets.NONE else nativeBarInsets()
        val zones = navigationZones(
            screen.x, screen.y, native.left, native.right, native.bottom, gestureBar, homeOnly,
            service.resources.displayMetrics.density,
            homeBack = homeOnly && onPanelBack != null,
        ).filter { !panelOnly || it.direction != 0 }
        if (views.isNotEmpty() && this.homeOnly == homeOnly && this.gestureBar == gestureBar &&
            displayedZones == zones
        ) {
            panelBackHandler = onPanelBack
            return true
        }
        hide()
        panelBackHandler = onPanelBack
        this.homeOnly = homeOnly
        this.gestureBar = gestureBar
        displayedZones = zones
        if (zones.isEmpty()) NavigationLog.record(service, "Zona gestur tidak tersedia", failure = true)
        runCatching { zones.forEach { add(it, screen.x) } }.onFailure {
            NavigationLog.record(service, "Gagal memasang zona gestur (${it.javaClass.simpleName})", failure = true)
            hide()
        }
        return views.isNotEmpty()
    }

    fun hide() {
        panelBackHandler = null
        views.forEach { view ->
            runCatching { windows.removeViewImmediate(view) }.onFailure {
                NavigationLog.record(service, "Gagal melepas zona gestur (${it.javaClass.simpleName})", failure = true)
            }
        }
        views.clear()
        displayedZones = emptyList()
    }

    fun redraw() {
        views.forEach(View::invalidate)
    }

    private fun add(zone: NavigationZone, screenWidth: Int) {
        val direction = zone.direction
        val triggerDistance = zone.triggerDistance
        val view = object : View(service) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val bubble = Path()
            var panelBack: ((Float?, Boolean) -> Unit)? = null
            val stalled = Runnable {
                panelBack?.invoke(null, false)
                panelBack = null
                feedback = 0f
                invalidate()
                NavigationLog.record(service, "Indikator gestur tidak menerima gerakan atau pelepasan selama 5 detik", failure = true)
            }
            var feedback = 0f
            var fingerY = 0f

            override fun onDetachedFromWindow() {
                panelBack?.invoke(null, false)
                panelBack = null
                removeCallbacks(stalled)
                super.onDetachedFromWindow()
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                if (direction == 0 && NavigationService.navigationZonePreview) {
                    paint.color = when {
                        zone.recents -> 0xAD5935AD.toInt()
                        homeOnly -> 0xAD795511.toInt()
                        else -> 0xAD006754.toInt()
                    }
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                    paint.color = android.graphics.Color.WHITE
                    paint.textSize = px(11).toFloat()
                    paint.textAlign = Paint.Align.CENTER
                    val label = when {
                        zone.recents -> service.getString(R.string.nav_zone_label_recents)
                        homeOnly -> service.getString(R.string.nav_zone_label_home_hold)
                        else -> service.getString(R.string.nav_zone_label_home)
                    }
                    canvas.drawText(label, width / 2f, (height - paint.ascent() - paint.descent()) / 2f, paint)
                }
                if (feedback <= 0f) return
                paint.color = 0xFF8BEAD9.toInt()
                paint.alpha = (feedback * 210f).toInt()
                paint.strokeWidth = px(4).toFloat()
                paint.strokeCap = Paint.Cap.ROUND
                if (direction == 0) {
                    val center = width / 2f
                    val half = px(20) + px(10) * feedback
                    val y = height / 2f - px(5) * feedback
                    canvas.drawLine(center - half, y, center + half, y, paint)
                } else {
                    val y = fingerY.coerceIn(px(8).toFloat(), (height - px(8)).coerceAtLeast(px(8)).toFloat())
                    val edge = if (direction > 0) 0f else width.toFloat()
                    val depth = width * (.65f + .35f * feedback)
                    val inside = edge + direction * (depth - .5f)
                    val span = px(36) + px(18) * feedback
                    bubble.rewind()
                    bubble.moveTo(edge, y - span)
                    bubble.cubicTo(edge, y - span * .42f, inside, y - span * .33f, inside, y)
                    bubble.cubicTo(inside, y + span * .33f, edge, y + span * .42f, edge, y + span)
                    bubble.close()
                    paint.color = 0xFF14171C.toInt()
                    paint.alpha = (232 * feedback).toInt()
                    canvas.drawPath(bubble, paint)
                    paint.color = android.graphics.Color.WHITE
                    paint.alpha = (255 * feedback).toInt()
                    paint.strokeWidth = px(2).toFloat() 
                    val center = edge + direction * depth * .49f
                    val arrow = depth * .19f * direction
                    canvas.drawLine(center - arrow, y - px(5), center + arrow, y, paint)
                    canvas.drawLine(center + arrow, y, center - arrow, y + px(5), paint)
                }
            }
        }.apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            var startX = 0f
            var startY = 0f
            var reachedAt: Long? = null
            var singleFinger = true
            var intendedSwipe = false
            val swipeZone = when {
                direction > 0 -> "Tepi kiri"
                direction < 0 -> "Tepi kanan"
                zone.recents -> "Zona bawah Recents"
                else -> "Zona bawah Home"
            }
            val touchSlop = android.view.ViewConfiguration.get(service).scaledTouchSlop.toFloat()
            fun recordSwipe() {
                if (!intendedSwipe) {
                    intendedSwipe = true
                    NavigationLog.recordStage(service, "last_swipe", swipeZone)
                }
            }
            setOnTouchListener { _, event ->
                val dx = event.rawX - startX
                val dy = event.rawY - startY
                val forward = if (direction == 0) -dy else dx * direction
                val cross = if (direction == 0) dx else dy
                val triggered = forward >= triggerDistance && forward > abs(cross) * 1.35f
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        panelBack = panelBackHandler.takeIf { homeOnly && direction != 0 }
                        startX = event.rawX
                        startY = event.rawY
                        reachedAt = null
                        singleFinger = true
                        intendedSwipe = false
                        fingerY = event.y
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        singleFinger = false
                        panelBack?.invoke(null, false)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (forward > maxOf(abs(cross) * 1.35f, touchSlop)) recordSwipe()
                        reachedAt = if (triggered) reachedAt ?: event.eventTime else null
                        feedback = if (singleFinger && forward > abs(cross)) (forward / triggerDistance).coerceIn(0f, 1f) else 0f
                        if (singleFinger) {
                            val progress = forward.takeIf { it > maxOf(abs(cross) * 1.35f, touchSlop) }
                                ?.let { (it / screenWidth).coerceIn(0f, 1f) * direction }
                            panelBack?.invoke(progress, false)
                        }
                        fingerY = event.y
                        removeCallbacks(stalled)
                        if (feedback > 0f) postDelayed(stalled, 5_000)
                        invalidate()
                    }
                    MotionEvent.ACTION_UP -> {
                        removeCallbacks(stalled)
                        feedback = 0f
                        invalidate()
                        val back = panelBack
                        panelBack = null
                        if (back != null) {
                            back(null, triggered && singleFinger)
                        } else if (triggered && singleFinger) {
                            recordSwipe()
                            val held = reachedAt?.let { event.eventTime - it >= 300 } ?: false
                            val action = when {
                                direction != 0 -> SystemNavigationAction.Back
                                zone.recents || held -> SystemNavigationAction.Recents
                                else -> SystemNavigationAction.Home
                            }
                            if (homeOnly && action == SystemNavigationAction.Home) {
                                service.handleLauncherHomeGesture()
                            } else if (!homeOnly || action == SystemNavigationAction.Recents) {
                                service.performLoggedAction(action.action, "Gestur · ${service.getString(action.label)}")
                            }
                        } else if (intendedSwipe) {
                            val reason = if (singleFinger) "belum memenuhi ambang saat dilepas" else "lebih dari satu jari"
                            NavigationLog.record(service, "Gestur tidak dijalankan · $reason", failure = true)
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        panelBack?.invoke(null, false)
                        panelBack = null
                        removeCallbacks(stalled)
                        if (intendedSwipe) NavigationLog.record(service, "Gestur dibatalkan Android", failure = true)
                        feedback = 0f
                        invalidate()
                    }
                }
                true
            }
        }
        val layout = WindowManager.LayoutParams(
            zone.width, zone.height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = zone.left
            y = zone.top
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        windows.addView(view, layout)
        views.add(view)
    }

    fun gestureBarEnabled(): Boolean =
        Settings.Global.getInt(service.contentResolver, GestureBarSetting, 0) == 1

    @Suppress("DiscouragedApi")
    private fun nativeBarInsets(): android.graphics.Insets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windows.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            if (insets != android.graphics.Insets.NONE) return insets
        }
        val resources = service.resources
        val heightId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val bottom = if (heightId != 0) resources.getDimensionPixelSize(heightId) else px(48)
        return android.graphics.Insets.of(0, 0, 0, bottom)
    }

    private fun px(dp: Int) = (dp * service.resources.displayMetrics.density).roundToInt()
    companion object {
        const val GestureBarSetting = "force_fsg_nav_bar"
    }
}
