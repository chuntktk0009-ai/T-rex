package com.example.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.DinoBuddyApp
import com.example.MainActivity
import com.example.R
import com.example.data.CareEngine
import com.example.data.DinoAnimationState
import com.example.data.DinoData
import com.example.data.DinoPreferencesRepository
import com.example.data.PetFeedbackType
import com.example.renderer3d.DinoGlbRenderer
import com.example.sound.DinoSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

object DinoOverlayRuntimeState {
    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isPetVisible = MutableStateFlow(false)
    val isPetVisible: StateFlow<Boolean> = _isPetVisible.asStateFlow()

    internal fun update(running: Boolean, visible: Boolean) {
        _isServiceRunning.value = running
        _isPetVisible.value = visible
    }
}

class DinoOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var repository: DinoPreferencesRepository
    private lateinit var soundPlayer: DinoSoundPlayer

    private var petContainer: FrameLayout? = null
    private var petParams: WindowManager.LayoutParams? = null
    private var petBadgeView: TextView? = null
    private var dinoRenderer: DinoGlbRenderer? = null

    private var quickPanelView: LinearLayout? = null
    private var quickPanelParams: WindowManager.LayoutParams? = null
    private var quickStatsText: TextView? = null
    private var quickSleepButton: TextView? = null

    private var currentData: DinoData = DinoData()
    private var isHidden: Boolean = false
    private var tickerJob: Job? = null
    private var badgeHideJob: Job? = null
    private var isForegroundStarted: Boolean = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val app = application as DinoBuddyApp
        repository = app.repository
        soundPlayer = app.soundPlayer
        DinoOverlayRuntimeState.update(running = true, visible = false)

        serviceScope.launch {
            repository.dinoDataFlow.collectLatest { data ->
                currentData = data
                dinoRenderer?.setBaseAnimationState(CareEngine.resolveBaseAnimation(data))
                refreshQuickPanelContent()
                if (isForegroundStarted) {
                    updateNotification()
                }
            }
        }

        startPeriodicTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!OverlayPermissionHelper.canDrawOverlays(this)) {
            stopAndCleanup()
            return START_NOT_STICKY
        }

        ensureForeground()

        when (intent?.action) {
            ACTION_HIDE -> hidePetOverlay()
            ACTION_SHOW -> showPetOverlay()
            ACTION_STOP -> {
                stopAndCleanup()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_ANIM -> {
                val animName = intent.getStringExtra(EXTRA_ANIM_NAME)
                val anim = DinoAnimationState.entries.firstOrNull { it.name == animName }
                if (anim != null && !isHidden) {
                    dinoRenderer?.playOneShot(anim)
                }
            }
            else -> showPetOverlay()
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val params = petParams ?: return
        val container = petContainer ?: return
        val clamped = clampPosition(params.x, params.y, container.width.coerceAtLeast(dp(PET_SIZE_DP)))
        params.x = clamped.first
        params.y = clamped.second
        runCatching { windowManager.updateViewLayout(container, params) }
        serviceScope.launch {
            repository.saveOverlayPosition(params.x, params.y)
        }
        dismissQuickPanel()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        badgeHideJob?.cancel()
        removeQuickPanel()
        removePetWindow()
        DinoOverlayRuntimeState.update(running = false, visible = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureForeground() {
        val notification = buildNotification()
        if (!isForegroundStarted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundStarted = true
        } else {
            updateNotification()
        }
    }

    private fun showPetOverlay() {
        if (!OverlayPermissionHelper.canDrawOverlays(this)) {
            stopAndCleanup()
            return
        }
        isHidden = false
        serviceScope.launch { repository.setOverlayHidden(false) }

        if (petContainer == null) {
            createPetWindow()
        } else {
            petContainer?.visibility = View.VISIBLE
            dinoRenderer?.start()
        }
        DinoOverlayRuntimeState.update(running = true, visible = true)
        updateNotification()
    }

    private fun hidePetOverlay() {
        isHidden = true
        dismissQuickPanel()
        dinoRenderer?.stop()
        removePetWindow()
        serviceScope.launch { repository.setOverlayHidden(true) }
        DinoOverlayRuntimeState.update(running = true, visible = false)
        updateNotification()
    }

    private fun stopAndCleanup() {
        dismissQuickPanel()
        removePetWindow()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        DinoOverlayRuntimeState.update(running = false, visible = false)
        stopSelf()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createPetWindow() {
        val sizePx = dp(PET_SIZE_DP)
        val clamped = clampPosition(currentData.overlayX, currentData.overlayY, sizePx)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clamped.first
            y = clamped.second
        }

        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
        }

        val textureView = TextureView(this).apply {
            isOpaque = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val badge = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.parseColor("#163020"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EEFFFDF5"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#4CAF50"))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        }

        container.addView(textureView)
        container.addView(badge)

        val renderer = DinoGlbRenderer(applicationContext, isOverlayMode = true)
        if (renderer.attachTo(textureView)) {
            renderer.setBaseAnimationState(CareEngine.resolveBaseAnimation(currentData))
            renderer.start()
            dinoRenderer = renderer
        } else {
            renderer.release()
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    handleSingleTap()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    toggleQuickPanel()
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    isDragging = true
                    container.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    container.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start()
                    showFloatingBadge("Kéo để di chuyển")
                }
            }
        )

        container.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (!isDragging && (abs(dx) > touchSlop * 2 || abs(dy) > touchSlop * 2)) {
                        isDragging = true
                        dismissQuickPanel()
                    }
                    if (isDragging) {
                        val next = clampPosition(initialX + dx, initialY + dy, sizePx)
                        params.x = next.first
                        params.y = next.second
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        container.animate().scaleX(1.0f).scaleY(1.0f).setDuration(120).start()
                        isDragging = false
                        serviceScope.launch {
                            repository.saveOverlayPosition(params.x, params.y)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        petContainer = container
        petParams = params
        petBadgeView = badge
        runCatching { windowManager.addView(container, params) }
    }

    private fun removePetWindow() {
        dinoRenderer?.release()
        dinoRenderer = null
        petContainer?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        petContainer = null
        petParams = null
        petBadgeView = null
    }

    private fun handleSingleTap() {
        serviceScope.launch {
            val result = repository.pet()
            soundPlayer.play(
                if (result.leveledUp) DinoSoundPlayer.Effect.LEVEL_UP else DinoSoundPlayer.Effect.HAPPY_CHIRP,
                result.updatedData.soundEnabled
            )
            val anim = if ((System.currentTimeMillis() / 1000L) % 2L == 0L) {
                DinoAnimationState.HAPPY
            } else {
                DinoAnimationState.JUMP
            }
            dinoRenderer?.playOneShot(anim)
            showFloatingBadge(if (result.leveledUp) "Lên Cấp ${result.updatedData.level}!" else "♥ Vui quá!")
        }
    }

    private fun showFloatingBadge(text: String) {
        val badge = petBadgeView ?: return
        badge.text = text
        badge.visibility = View.VISIBLE
        badge.alpha = 1f
        badgeHideJob?.cancel()
        badgeHideJob = serviceScope.launch {
            delay(1_800L)
            badge.visibility = View.GONE
        }
    }

    private fun toggleQuickPanel() {
        if (quickPanelView != null) {
            dismissQuickPanel()
        } else {
            showQuickPanel()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showQuickPanel() {
        val anchorParams = petParams ?: return
        if (!OverlayPermissionHelper.canDrawOverlays(this)) return

        val panelWidth = dp(236)
        val metrics = resources.displayMetrics
        val panelX = if (anchorParams.x + dp(PET_SIZE_DP) + panelWidth + dp(8) < metrics.widthPixels) {
            anchorParams.x + dp(PET_SIZE_DP) - dp(12)
        } else {
            (anchorParams.x - panelWidth + dp(12)).coerceAtLeast(dp(12))
        }
        val panelY = anchorParams.y.coerceIn(dp(40), (metrics.heightPixels - dp(290)).coerceAtLeast(dp(40)))

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = panelX
            y = panelY
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F8FFFDF7"))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(2), Color.parseColor("#66BB6A"))
            }
            elevation = dp(10).toFloat()
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    dismissQuickPanel()
                    true
                } else {
                    false
                }
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "${currentData.name} • Cấp ${currentData.level}"
            setTextColor(Color.parseColor("#163020"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = createPillButton("✕", "#E8F5E9", "#1B5E20") {
            dismissQuickPanel()
        }
        header.addView(title)
        header.addView(closeBtn)
        card.addView(header)

        val statsView = TextView(this).apply {
            setTextColor(Color.parseColor("#355E3B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(6), 0, dp(10))
        }
        quickStatsText = statsView
        card.addView(statsView)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row1.addView(createActionChip("🍎 Cho ăn", "#FFF0E6", "#BF360C") {
            performQuickAction {
                val res = repository.feed()
                playResultEffect(res.triggeredAnimation, DinoSoundPlayer.Effect.EAT_NOM, res.leveledUp, res.updatedData.soundEnabled)
                showFloatingBadge("🍎 Măm ngon!")
            }
        }, weightParams())
        row1.addView(spacer(dp(8)))
        row1.addView(createActionChip("⚽ Chơi", "#E8F5E9", "#1B5E20") {
            performQuickAction {
                val res = repository.play()
                val effect = if (res.feedbackType == PetFeedbackType.TIRED_WARNING) {
                    DinoSoundPlayer.Effect.SLEEP_LULLABY
                } else {
                    DinoSoundPlayer.Effect.JUMP_BOING
                }
                playResultEffect(res.triggeredAnimation, effect, res.leveledUp, res.updatedData.soundEnabled)
                showFloatingBadge(if (res.feedbackType == PetFeedbackType.TIRED_WARNING) "Buồn ngủ..." else "⚽ Vui quá!")
            }
        }, weightParams())
        card.addView(row1)

        card.addView(verticalSpacer(dp(8)))

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val sleepBtn = createActionChip(
            if (currentData.isSleeping) "☀️ Đánh thức" else "🌙 Ngủ",
            "#E3F2FD",
            "#0D47A1"
        ) {
            performQuickAction {
                val res = repository.toggleSleep()
                val effect = if (res.updatedData.isSleeping) DinoSoundPlayer.Effect.SLEEP_LULLABY else DinoSoundPlayer.Effect.HAPPY_CHIRP
                playResultEffect(res.triggeredAnimation, effect, res.leveledUp, res.updatedData.soundEnabled)
                showFloatingBadge(if (res.updatedData.isSleeping) "Zzz..." else "Chào buổi sáng!")
            }
        }
        quickSleepButton = sleepBtn
        row2.addView(sleepBtn, weightParams())
        row2.addView(spacer(dp(8)))
        row2.addView(createActionChip("💚 Vuốt ve", "#FCE4EC", "#880E4F") {
            performQuickAction {
                val res = repository.pet()
                playResultEffect(res.triggeredAnimation, DinoSoundPlayer.Effect.HAPPY_CHIRP, res.leveledUp, res.updatedData.soundEnabled)
                showFloatingBadge("♥ Thích quá!")
            }
        }, weightParams())
        card.addView(row2)

        card.addView(verticalSpacer(dp(10)))

        val row3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        row3.addView(createActionChip("🏠 Mở App", "#F1F8E9", "#33691E") {
            dismissQuickPanel()
            val launch = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(launch)
        }, weightParams())
        row3.addView(spacer(dp(6)))
        row3.addView(createActionChip("👁 Ẩn", "#ECEFF1", "#37474F") {
            hidePetOverlay()
        }, weightParams())
        row3.addView(spacer(dp(6)))
        row3.addView(createActionChip("✖ Tắt", "#FFEBEE", "#B71C1C") {
            stopAndCleanup()
        }, weightParams())
        card.addView(row3)

        quickPanelView = card
        quickPanelParams = params
        refreshQuickPanelContent()
        runCatching { windowManager.addView(card, params) }
    }

    private fun refreshQuickPanelContent() {
        quickStatsText?.text =
            "Đói: ${currentData.hungerInt}% • Vui: ${currentData.happinessInt}%\n" +
                "Năng lượng: ${currentData.energyInt}% • Khỏe: ${currentData.healthInt}%"
        quickSleepButton?.text = if (currentData.isSleeping) "☀️ Đánh thức" else "🌙 Ngủ"
    }

    private fun performQuickAction(block: suspend () -> Unit) {
        serviceScope.launch {
            block()
        }
    }

    private fun playResultEffect(
        anim: DinoAnimationState,
        effect: DinoSoundPlayer.Effect,
        leveledUp: Boolean,
        soundEnabled: Boolean
    ) {
        dinoRenderer?.playOneShot(anim)
        soundPlayer.play(if (leveledUp) DinoSoundPlayer.Effect.LEVEL_UP else effect, soundEnabled)
    }

    private fun dismissQuickPanel() {
        removeQuickPanel()
    }

    private fun removeQuickPanel() {
        quickPanelView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        quickPanelView = null
        quickPanelParams = null
        quickStatsText = null
        quickSleepButton = null
    }

    private fun createPillButton(text: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            this.text = text
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createActionChip(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(fgHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun weightParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun spacer(widthPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(widthPx, 1)
    }

    private fun verticalSpacer(heightPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, heightPx)
    }

    private fun clampPosition(x: Int, y: Int, sizePx: Int): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - sizePx).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - sizePx).coerceAtLeast(0)
        return x.coerceIn(0, maxX) to y.coerceIn(0, maxY)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun startPeriodicTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var tickCount = 0
            while (isActive) {
                delay(30_000L)
                if (!OverlayPermissionHelper.canDrawOverlays(this@DinoOverlayService)) {
                    stopAndCleanup()
                    break
                }
                val synced = repository.syncElapsedTime()
                tickCount += 1
                // Play a brief gentle walk/happy burst occasionally when awake and feeling good
                if (!isHidden && !synced.isSleeping && synced.happinessInt >= 45 && synced.energyInt >= 25 && tickCount % 2 == 0) {
                    dinoRenderer?.playOneShot(DinoAnimationState.WALK, 1600L)
                }
            }
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleVisibilityIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, DinoOverlayService::class.java).apply {
                action = if (isHidden) ACTION_SHOW else ACTION_HIDE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, DinoOverlayService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLabel = if (isHidden) {
            getString(R.string.notification_action_show)
        } else {
            getString(R.string.notification_action_hide)
        }

        val statusSummary = "${currentData.name} (Cấp ${currentData.level}) • Đói ${currentData.hungerInt}% • Vui ${currentData.happinessInt}%"

        return NotificationCompat.Builder(this, DinoBuddyApp.OVERLAY_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_dino_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(statusSummary)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, toggleLabel, toggleVisibilityIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    companion object {
        private const val NOTIFICATION_ID = 7001
        private const val PET_SIZE_DP = 160

        const val ACTION_SHOW = "com.example.action.SHOW_DINO"
        const val ACTION_HIDE = "com.example.action.HIDE_DINO"
        const val ACTION_STOP = "com.example.action.STOP_DINO"
        const val ACTION_TRIGGER_ANIM = "com.example.action.TRIGGER_ANIM"
        const val EXTRA_ANIM_NAME = "extra_anim_name"

        fun startShow(context: Context) {
            val intent = Intent(context, DinoOverlayService::class.java).apply {
                action = ACTION_SHOW
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun hide(context: Context) {
            if (!DinoOverlayRuntimeState.isServiceRunning.value) return
            val intent = Intent(context, DinoOverlayService::class.java).apply {
                action = ACTION_HIDE
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            if (!DinoOverlayRuntimeState.isServiceRunning.value) return
            val intent = Intent(context, DinoOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun triggerAnimationIfRunning(context: Context, anim: DinoAnimationState) {
            if (!DinoOverlayRuntimeState.isServiceRunning.value || !DinoOverlayRuntimeState.isPetVisible.value) return
            val intent = Intent(context, DinoOverlayService::class.java).apply {
                action = ACTION_TRIGGER_ANIM
                putExtra(EXTRA_ANIM_NAME, anim.name)
            }
            context.startService(intent)
        }
    }
}
