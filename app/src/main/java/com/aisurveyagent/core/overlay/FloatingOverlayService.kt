package com.aisurveyagent.core.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.aisurveyagent.core.service.AgentForegroundService
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FloatingOverlayService : Service() {

    @Inject lateinit var overlayActionBus: OverlayActionBus

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var controlsContainer: LinearLayout? = null
    private var isMinimized = false

    companion object {
        fun show(context: Context) {
            context.startService(Intent(context, FloatingOverlayService::class.java))
        }

        fun hide(context: Context) {
            context.stopService(Intent(context, FloatingOverlayService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showOverlayView()
    }

    private fun showOverlayView() {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 16
            y = 180
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E61E1E2E"))
            setPadding(20, 16, 20, 16)
        }

        val header = TextView(this).apply {
            text = "AI Survey Agent"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        container.addView(header)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        controlsContainer = controls

        fun makeBtn(label: String, bgHex: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor(bgHex))
                setOnClickListener { onClick() }
            }
        }

        // 6 Mandatory Controls: Approve, Reject, Edit, Pause/Resume, Minimize, Emergency Stop
        controls.addView(makeBtn("Approve", "#2E7D32") { overlayActionBus.emit(OverlayAction.APPROVED) })
        controls.addView(makeBtn("Reject", "#616161") { overlayActionBus.emit(OverlayAction.REJECTED) })
        controls.addView(makeBtn("Edit", "#1565C0") { overlayActionBus.emit(OverlayAction.EDIT_REQUESTED) })

        val pauseBtn = makeBtn("Pause", "#EF6C00") {}
        pauseBtn.setOnClickListener {
            if (overlayActionBus.isPaused.value) {
                overlayActionBus.emit(OverlayAction.RESUMED)
                pauseBtn.text = "Pause"
            } else {
                overlayActionBus.emit(OverlayAction.PAUSED)
                pauseBtn.text = "Resume"
            }
        }
        controls.addView(pauseBtn)

        controls.addView(makeBtn("EMERGENCY STOP", "#C62828") {
            overlayActionBus.emit(OverlayAction.EMERGENCY_STOPPED)
            AgentForegroundService.emergencyStop(this)
            stopSelf()
        })

        val minBtn = makeBtn("Minimize", "#455A64") {}
        minBtn.setOnClickListener {
            isMinimized = !isMinimized
            controls.visibility = if (isMinimized) View.GONE else View.VISIBLE
            minBtn.text = if (isMinimized) "Expand" else "Minimize"
        }

        container.addView(controls)
        container.addView(minBtn)

        rootView = container
        windowManager?.addView(container, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        rootView?.let { windowManager?.removeView(it) }
        rootView = null
    }
}
