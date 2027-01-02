package com.aisurveyagent.core.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.BadTokenException
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.service.AgentForegroundService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FloatingOverlayService : Service() {

    @Inject lateinit var overlayActionBus: OverlayActionBus
    @Inject lateinit var orchestrator: SurveyAgentOrchestrator
    @Inject lateinit var overlayPreferences: OverlayPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var proposalTextView: TextView? = null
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
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        if (windowManager == null || !showOverlayView()) {
            stopSelf()
            return
        }
        observeProposals()
    }

    private fun observeProposals() {
        serviceScope.launch {
            orchestrator.proposal.collect { p ->
                val alertPrefix = if (p.isAttentionCheck) "⚠️ ATTENTION CHECK! Verify manually\\n" else ""
                proposalTextView?.setTextColor(
                    if (p.isAttentionCheck) Color.parseColor("#FFAB40") else Color.parseColor("#CFD8DC")
                )
                proposalTextView?.text = "${alertPrefix}Q: ${p.question}\\nA: ${p.proposedAnswer.ifBlank { "-" }}\\n[${p.status} • ${p.confidence}]"
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlayView(): Boolean {
        val manager = windowManager ?: return false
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
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 180
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E61E1E2E"))
            setPadding(20, 16, 20, 16)
            alpha = overlayPreferences.toAlphaFloat()
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        val header = TextView(this).apply {
            text = "⠿ AI Survey Agent (Drag)"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 4, 0, 8)
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        if (rootView === container && container.isAttachedToWindow) {
                            try {
                                manager.updateViewLayout(container, params)
                            } catch (_: IllegalArgumentException) {
                                stopSelf()
                            } catch (_: SecurityException) {
                                stopSelf()
                            }
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        container.addView(header)

        val proposalView = TextView(this).apply {
            text = "Waiting for survey..."
            setTextColor(Color.parseColor("#CFD8DC"))
            textSize = 11f
            maxWidth = 520
            setPadding(0, 6, 0, 8)
        }
        proposalTextView = proposalView
        container.addView(proposalView)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun makeBtn(label: String, bgHex: String, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor(bgHex))
                setOnClickListener { onClick() }
            }
        }

        controls.addView(makeBtn("Approve", "#2E7D32") {
            overlayActionBus.emit(OverlayAction.APPROVED)
            orchestrator.applyOverlayAction(OverlayAction.APPROVED)
        })
        controls.addView(makeBtn("Reject", "#616161") {
            overlayActionBus.emit(OverlayAction.REJECTED)
            orchestrator.applyOverlayAction(OverlayAction.REJECTED)
        })
        controls.addView(makeBtn("Edit", "#1565C0") {
            overlayActionBus.emit(OverlayAction.EDIT_REQUESTED)
            orchestrator.applyOverlayAction(OverlayAction.EDIT_REQUESTED)
        })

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
            orchestrator.applyOverlayAction(OverlayAction.EMERGENCY_STOPPED)
            AgentForegroundService.emergencyStop(this)
            stopSelf()
        })

        val minBtn = makeBtn("Minimize", "#455A64") {}
        minBtn.setOnClickListener {
            isMinimized = !isMinimized
            controls.visibility = if (isMinimized) View.GONE else View.VISIBLE
            proposalView.visibility = if (isMinimized) View.GONE else View.VISIBLE
            minBtn.text = if (isMinimized) "Expand" else "Minimize"
        }

        container.addView(controls)
        container.addView(minBtn)

        return try {
            manager.addView(container, params)
            rootView = container
            true
        } catch (_: BadTokenException) {
            proposalTextView = null
            false
        } catch (_: SecurityException) {
            proposalTextView = null
            false
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        val view = rootView
        rootView = null
        proposalTextView = null
        if (view != null) {
            try {
                if (view.isAttachedToWindow) {
                    windowManager?.removeViewImmediate(view)
                }
            } catch (_: IllegalArgumentException) {
                // The window was already detached by the system.
            } catch (_: SecurityException) {
                // Overlay permission may have been revoked during teardown.
            }
        }
        windowManager = null
        super.onDestroy()
    }
}
