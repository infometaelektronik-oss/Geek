package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.repository.ConverterRepository
import com.example.hardware.ConverterInputMode
import com.example.hardware.InputModeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingBarService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_FLOATING_BAR"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_BAR"
        private const val CHANNEL_ID = "johf_floating_bar_channel"
        private const val NOTIFICATION_ID = 1200

        fun start(context: Context) {
            val intent = Intent(context, FloatingBarService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBarService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var modeChip: TextView? = null
    private var recoilChip: TextView? = null
    private var gameLabel: TextView? = null
    private var isUserStopping = false

    private lateinit var repository: ConverterRepository

    override fun onCreate() {
        super.onCreate()
        repository = ConverterRepository(this, AppDatabase.getInstance(this))
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundSafely()

        if (Settings.canDrawOverlays(this)) {
            attachOverlayWindow()
            InputModeController.setFloatingBarRunning(true)
            serviceScope.launch {
                repository.addLog(
                    "OVERLAY",
                    "OK",
                    "Floating Bar Baslatildi",
                    "Foreground Service + Watchdog korumasi ile kayan kontrol cubugu aktif."
                )
            }
        } else {
            InputModeController.setFloatingBarRunning(false)
            serviceScope.launch {
                repository.addLog(
                    "OVERLAY",
                    "ERROR",
                    "Overlay Izni Eksik",
                    "SYSTEM_ALERT_WINDOW izni verilmedigi icin kayan cubuk cizilemedi."
                )
            }
            stopSelf()
            return
        }

        serviceScope.launch {
            InputModeController.state.collect { state ->
                updateOverlayViews(
                    mode = state.mode,
                    gameName = state.activeGameName,
                    noRecoil = state.noRecoilActive
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isUserStopping = true
                serviceScope.launch {
                    repository.setFloatingBarDesired(false)
                    OverlayWatchdogScheduler.cancel(this@FloatingBarService)
                }
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                if (overlayView == null && Settings.canDrawOverlays(this)) {
                    attachOverlayWindow()
                    InputModeController.setFloatingBarRunning(true)
                }
                OverlayWatchdogScheduler.schedule(this)
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!isUserStopping) {
            sendBroadcast(Intent(this, OverlayWatchdogReceiver::class.java))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        detachOverlayWindow()
        InputModeController.setFloatingBarRunning(false)
        if (!isUserStopping) {
            serviceScope.launch(Dispatchers.IO) {
                val prefs = repository.userPrefs.first()
                if (prefs.floatingBarDesired && prefs.watchdogEnabled) {
                    sendBroadcast(Intent(this@FloatingBarService, OverlayWatchdogReceiver::class.java))
                }
            }
        }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.fgs_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.fgs_channel_description)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingBarService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.fgs_notification_title))
            .setContentText(getString(R.string.fgs_notification_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Kapat", stopIntent)
            .build()
    }

    private fun attachOverlayWindow() {
        if (overlayView != null) return

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = dp(96)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#EA0E1726"))
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
            elevation = dp(8).toFloat()
        }

        val dragBadge = TextView(this).apply {
            text = "::: JOHF"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(4), dp(6), dp(8), dp(6))
        }

        val gLabel = TextView(this).apply {
            text = "Delta Force"
            setTextColor(Color.parseColor("#EAF2FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(6), dp(6), dp(8), dp(6))
        }
        gameLabel = gLabel

        val mChip = TextView(this).apply {
            text = "F5: OYUN"
            setTextColor(Color.parseColor("#001F26"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#00E5FF"))
            }
            setOnClickListener {
                InputModeController.toggleMode("Floating Bar F5")
            }
        }
        modeChip = mChip

        val rChip = TextView(this).apply {
            text = "SEKMEME: AC"
            setTextColor(Color.parseColor("#00E676"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                val cur = InputModeController.state.value.noRecoilActive
                InputModeController.setNoRecoilActive(!cur)
            }
        }
        recoilChip = rChip

        val openBtn = TextView(this).apply {
            text = "PANEL"
            setTextColor(Color.parseColor("#FFB300"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener {
                val launch = Intent(this@FloatingBarService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#FF5252"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(8), dp(6), dp(4), dp(6))
            setOnClickListener {
                isUserStopping = true
                serviceScope.launch { repository.setFloatingBarDesired(false) }
                stopSelf()
            }
        }

        container.addView(dragBadge)
        container.addView(gLabel)
        container.addView(mChip)
        container.addView(rChip)
        container.addView(openBtn)
        container.addView(closeBtn)

        attachDragListener(container, dragBadge)

        try {
            windowManager?.addView(container, params)
            overlayView = container
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun attachDragListener(container: View, dragHandle: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        dragHandle.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 4 || abs(dy) > 4) moved = true
                    lp.x = initialX + dx
                    lp.y = initialY + dy
                    try {
                        windowManager?.updateViewLayout(container, lp)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) dragHandle.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun updateOverlayViews(
        mode: ConverterInputMode,
        gameName: String,
        noRecoil: Boolean
    ) {
        gameLabel?.text = gameName.take(16)
        modeChip?.apply {
            if (mode == ConverterInputMode.GAME_MAPPING) {
                text = "F5: OYUN"
                setTextColor(Color.parseColor("#001F26"))
                (background as? GradientDrawable)?.setColor(Color.parseColor("#00E5FF"))
            } else {
                text = "F5: IMLEC"
                setTextColor(Color.parseColor("#261700"))
                (background as? GradientDrawable)?.setColor(Color.parseColor("#FFB300"))
            }
        }
        recoilChip?.apply {
            text = if (noRecoil) "SEKMEME: ON" else "SEKMEME: OFF"
            setTextColor(
                if (noRecoil) Color.parseColor("#00E676") else Color.parseColor("#9EB3D1")
            )
        }
    }

    private fun detachOverlayWindow() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
}
