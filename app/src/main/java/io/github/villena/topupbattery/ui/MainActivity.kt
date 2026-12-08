// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.method.LinkMovementMethod
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.gms.oss.licenses.OssLicensesMenuActivity
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.TopUpBatteryApp
import io.github.villena.topupbattery.data.BatteryOptimizationState
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.databinding.ActivityMainBinding
import io.github.villena.topupbattery.databinding.DialogAdbSyncBinding
import io.github.villena.topupbattery.notification.NotificationHelper
import io.github.villena.topupbattery.tile.ChargeLimitTileService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: ChargeLimitRepository
    private lateinit var shizukuController: ShizukuSetupController
    private var initialSyncDialog: AlertDialog? = null
    private var isAnimatingTopUpToggle = false
    private val buttonColorAnimator = PrimaryButtonColorAnimator()

    private val adbCommand: String by lazy {
        "adb shell pm grant $packageName ${Manifest.permission.WRITE_SECURE_SETTINGS}"
    }

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            repository.checkAndHandleExternalChange()
            refreshUi()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && repository.isOneTime100Active) {
            NotificationHelper.showOverrideActiveNotification(
                this,
                repository.overrideDeadlineMillis
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        playPendingThemeTransition()

        repository = ChargeLimitRepository.getInstance(applicationContext)
        shizukuController = ShizukuSetupController(
            activity = this,
            repository = repository,
            onShizukuUiChanged = {
                shizukuController.updateUi(binding.tvShizukuStatus, binding.btnGrantShizuku)
            },
            onPermissionGranted = { refreshUi() },
            onGrantButtonEnabledChanged = { enabled ->
                binding.btnGrantShizuku.isEnabled = enabled
            }
        )
        NotificationHelper.ensureChannels(this)

        setupThemeToggle()
        setupListeners()
        shizukuController.registerListeners()
    }

    private fun setupThemeToggle() {
        val isDark = TopUpBatteryApp.isNightModeActive(this)
        binding.btnThemeToggle.setImageResource(
            if (isDark) R.drawable.ic_theme_sun else R.drawable.ic_theme_moon
        )
        binding.btnInfo.setOnClickListener {
            binding.root.smoothScrollTo(0, binding.cardAbout.top)
        }
        binding.btnThemeToggle.setOnClickListener {
            captureThemeTransitionSnapshot()
            TopUpBatteryApp.toggleTheme(this)
        }
    }

    private fun captureThemeTransitionSnapshot() {
        val decor = window.decorView
        if (decor.width <= 0 || decor.height <= 0) return
        val bitmap = createBitmap(decor.width, decor.height)
        decor.draw(Canvas(bitmap))
        TopUpBatteryApp.setPendingTransitionBitmap(bitmap)
    }

    private fun playPendingThemeTransition() {
        val bitmap = TopUpBatteryApp.consumeTransitionBitmap() ?: return
        val decor = window.decorView as? ViewGroup ?: run {
            bitmap.recycle()
            return
        }
        val overlay = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_XY
        }
        decor.addView(
            overlay,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        overlay.animate()
            .alpha(0f)
            .setDuration(280L)
            .withEndAction {
                decor.removeView(overlay)
                bitmap.recycle()
            }
            .start()
    }

    override fun onResume() {
        super.onResume()
        repository.checkAndHandleExternalChange()
        repository.handleDeadlineExpired()
        repository.ensureOverrideNotificationVisible()
        registerSettingsObserver()
        registerPowerReceiver()
        refreshUi()
        if (!repository.hasWriteSecureSettings() && repository.hasAcceptedWelcome) {
            shizukuController.startPermissionPolling()
        }
    }

    override fun onPause() {
        shizukuController.stopPermissionPolling()
        unregisterSettingsObserver()
        unregisterPowerReceiver()
        super.onPause()
    }

    override fun onDestroy() {
        buttonColorAnimator.cancel()
        binding.btnPrimaryAction.animate().cancel()
        binding.tvChargingOptMode.animate().cancel()
        binding.tvStatusTitle.animate().cancel()
        binding.tvStatusDescription.animate().cancel()
        initialSyncDialog?.dismiss()
        initialSyncDialog = null
        shizukuController.unregisterListeners()
        super.onDestroy()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom
            )
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        binding.tvAdbCommand.text = adbCommand

        binding.btnPrimaryAction.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate()
                        .scaleX(0.95f)
                        .scaleY(0.95f)
                        .setDuration(90L)
                        .setInterpolator(null)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180L)
                        .setInterpolator(OvershootInterpolator(2f))
                        .start()
                }
            }
            false
        }

        binding.btnAddTile.setOnClickListener {
            if (repository.isTileAdded) {
                Toast.makeText(
                    this,
                    R.string.tile_already_added_toast,
                    Toast.LENGTH_LONG
                ).show()
            } else {
                launchSystemAddTilePrompt()
            }
        }

        binding.btnGrantShizuku.setOnClickListener {
            shizukuController.handleGrantAction()
        }

        binding.btnCopyAdb.setOnClickListener {
            val clipboard = getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("ADB Command", adbCommand))
        }

        binding.btnAcceptWelcome.setOnClickListener {
            repository.hasAcceptedWelcome = true
            refreshUi()
            if (!repository.hasWriteSecureSettings()) {
                shizukuController.startPermissionPolling()
            }
        }

        binding.cardChargingOptimization.setOnClickListener {
            startActivity(Intent(this, ChargingOptimizationActivity::class.java))
        }

        setupWelcomePermissionsCodeStyle()
        setupMainSyncNotice()
        setupAboutCard()
    }

    private fun setupMainSyncNotice() {
        val linkColor = MaterialColors.getColor(
            binding.tvMainSyncNotice,
            com.google.android.material.R.attr.colorPrimary
        )
        val builder = SpannableStringBuilder(getString(R.string.main_sync_notice))
        builder.append(" ")
        builder.appendInlineLink(
            getString(R.string.main_sync_notice_why),
            linkColor
        ) {
            (binding.root.getChildAt(0) as? ViewGroup)?.let { container ->
                TransitionManager.beginDelayedTransition(
                    container,
                    AutoTransition().setDuration(200L)
                )
            }
            binding.tvMainSyncNoticeDetail.isVisible = !binding.tvMainSyncNoticeDetail.isVisible
        }
        binding.tvMainSyncNotice.text = builder
        binding.tvMainSyncNotice.movementMethod = LinkMovementMethod.getInstance()
        binding.tvMainSyncNotice.highlightColor = Color.TRANSPARENT
        updateMainSyncNoticeDetail()
    }

    private fun updateMainSyncNoticeDetail() {
        val base = getString(R.string.main_sync_notice_explanation)
        binding.tvMainSyncNoticeDetail.text = if (repository.isTileAdded) {
            "$base ${getString(R.string.main_sync_notice_explanation_tile_tip)}"
        } else {
            base
        }
    }

    private fun setupWelcomePermissionsCodeStyle() {
        binding.tvWelcomePermissionsBody.setTextWithInlineCode(
            text = getString(R.string.welcome_permissions_body),
            token = "WRITE_SECURE_SETTINGS"
        )
    }

    private fun refreshUi() {
        updateAddTileButton()
        updateMainSyncNoticeDetail()

        val hasPermission = repository.syncPermissionState()
        if (hasPermission) {
            shizukuController.stopPermissionPolling()
        }
        val showWelcome = !hasPermission && !repository.hasAcceptedWelcome
        val headerActionsEnabled = !showWelcome
        binding.btnInfo.isEnabled = headerActionsEnabled
        binding.btnInfo.alpha = if (headerActionsEnabled) 1f else 0.35f
        binding.btnThemeToggle.isEnabled = headerActionsEnabled
        binding.btnThemeToggle.alpha = if (headerActionsEnabled) 1f else 0.35f

        binding.cardWelcome.visibility = if (showWelcome) View.VISIBLE else View.GONE
        binding.cardSetupGuide.visibility = if (!hasPermission && !showWelcome) View.VISIBLE else View.GONE
        binding.cardBatteryIllustration.visibility = if (hasPermission) View.VISIBLE else View.GONE
        binding.cardChargingOptimization.visibility = if (hasPermission) View.VISIBLE else View.GONE
        binding.cardMainStatus.visibility = if (hasPermission) View.VISIBLE else View.GONE
        binding.cardQuickTile.visibility =
            if (hasPermission && !repository.isTileAdded) View.VISIBLE else View.GONE

        if (!hasPermission) {
            binding.batteryIllustration.setState(BatteryIllustrationView.State.DISABLED)
            if (!showWelcome) {
                shizukuController.updateUi(binding.tvShizukuStatus, binding.btnGrantShizuku)
            }
            return
        }

        if (repository.needsInitialStateSync()) {
            showInitialStateSyncDialog()
        }

        if (repository.isOneTime100Active && repository.isDeadlineExpired()) {
            repository.handleDeadlineExpired()
        }

        val currentMode = repository.getBatteryOptimizationState()
        binding.tvChargingOptMode.text = when {
            repository.isOneTime100Active -> {
                val baseModeLabel = getString(
                    if (currentMode == BatteryOptimizationState.ADAPTIVE) {
                        R.string.charging_opt_topup_adaptive_label
                    } else {
                        R.string.charging_opt_topup_label
                    }
                )
                if (repository.isWaitingForUnplug) {
                    getString(R.string.charging_opt_mode_waiting_unplug, baseModeLabel)
                } else {
                    getString(
                        R.string.charging_opt_mode_hours,
                        baseModeLabel,
                        NotificationHelper.formatRemainingHours(repository.overrideDeadlineMillis)
                    )
                }
            }
            currentMode == BatteryOptimizationState.LIMIT_80 ->
                getString(R.string.charging_opt_limit_80_title)
            currentMode == BatteryOptimizationState.ADAPTIVE ->
                getString(R.string.charging_opt_adaptive_title)
            else -> getString(R.string.charging_opt_mode_off)
        }

        when {
            repository.isOneTime100Active -> {
                binding.batteryIllustration.setAdaptiveTopUp(repository.useAdaptiveDuringOverride)
                binding.batteryIllustration.setState(BatteryIllustrationView.State.ONE_TIME_100)
                if (repository.isWaitingForUnplug) {
                    binding.tvStatusTitle.setText(R.string.status_title_waiting_unplug)
                    binding.tvStatusDescription.setText(R.string.status_desc_waiting_unplug)
                } else {
                    val remaining = NotificationHelper.formatRemainingTime(
                        this,
                        repository.overrideDeadlineMillis
                    )
                    binding.tvStatusTitle.setText(R.string.status_title_one_time_100)
                    binding.tvStatusDescription.text =
                        getString(R.string.status_desc_one_time_100, remaining)
                }
                binding.btnPrimaryAction.setText(R.string.btn_cancel_100_24h)
                binding.btnPrimaryAction.setIconResource(R.drawable.ic_stop)
                applyPrimaryButtonColors(
                    bgColor = ContextCompat.getColor(this, R.color.btn_soft_red_bg),
                    fgColor = ContextCompat.getColor(this, R.color.btn_soft_red_fg)
                )
                binding.btnPrimaryAction.setOnClickListener {
                    animateTopUpToggle {
                        repository.cancelOneTime100Override()
                        refreshUi()
                    }
                }
            }
            currentMode == BatteryOptimizationState.LIMIT_80 -> {
                binding.batteryIllustration.setState(BatteryIllustrationView.State.LIMIT_80)
                binding.tvStatusTitle.setText(R.string.status_title_limit_80)
                binding.tvStatusDescription.setText(R.string.status_desc_limit_80)
                binding.btnPrimaryAction.setText(R.string.btn_start_100_24h)
                binding.btnPrimaryAction.setIconResource(R.drawable.ic_bolt)
                applyPrimaryButtonColors(
                    bgColor = ContextCompat.getColor(this, R.color.btn_soft_green_bg),
                    fgColor = ContextCompat.getColor(this, R.color.btn_soft_green_fg)
                )
                binding.btnPrimaryAction.setOnClickListener {
                    animateTopUpToggle {
                        requestNotificationsIfNeeded()
                        repository.startOneTime100Override()
                        refreshUi()
                    }
                }
            }
            else -> {
                binding.batteryIllustration.setState(BatteryIllustrationView.State.DISABLED)
                binding.tvStatusTitle.setText(R.string.status_title_limit_disabled)
                binding.tvStatusDescription.setText(
                    if (currentMode == BatteryOptimizationState.ADAPTIVE) {
                        R.string.status_desc_mode_adaptive
                    } else {
                        R.string.status_desc_mode_off
                    }
                )
                binding.btnPrimaryAction.setText(R.string.btn_open_battery_settings)
                binding.btnPrimaryAction.setIconResource(R.drawable.ic_settings)
                applyPrimaryButtonColors(
                    bgColor = MaterialColors.getColor(
                        binding.btnPrimaryAction,
                        com.google.android.material.R.attr.colorPrimary
                    ),
                    fgColor = MaterialColors.getColor(
                        binding.btnPrimaryAction,
                        com.google.android.material.R.attr.colorOnPrimary
                    )
                )
                binding.btnPrimaryAction.setOnClickListener {
                    startActivity(Intent(this, ChargingOptimizationActivity::class.java))
                }
            }
        }
    }

    private fun animateTopUpToggle(action: () -> Unit) {
        binding.tvChargingOptMode.animate().cancel()
        binding.tvStatusTitle.animate().cancel()
        binding.tvStatusDescription.animate().cancel()

        binding.tvChargingOptMode.alpha = 0f
        binding.tvStatusTitle.alpha = 0f
        binding.tvStatusDescription.alpha = 0f

        TransitionManager.beginDelayedTransition(
            binding.cardMainStatus,
            AutoTransition().setDuration(200L)
        )
        isAnimatingTopUpToggle = true
        try {
            action()
        } finally {
            isAnimatingTopUpToggle = false
        }

        binding.tvChargingOptMode.animate().alpha(1f).setDuration(160L).start()
        binding.tvStatusTitle.animate().alpha(1f).setDuration(160L).start()
        binding.tvStatusDescription.animate().alpha(1f).setDuration(160L).start()
    }

    private fun applyPrimaryButtonColors(bgColor: Int, fgColor: Int) {
        buttonColorAnimator.applyColors(
            button = binding.btnPrimaryAction,
            bgColor = bgColor,
            fgColor = fgColor,
            animate = isAnimatingTopUpToggle
        )
    }

    private fun requestNotificationsIfNeeded() {
        if (!NotificationHelper.hasPostNotificationsPermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun updateAddTileButton() {
        if (repository.isTileAdded) {
            binding.btnAddTile.alpha = 0.45f
            binding.btnAddTile.setText(R.string.btn_tile_already_added)
        } else {
            binding.btnAddTile.alpha = 1.0f
            binding.btnAddTile.setText(R.string.btn_add_tile)
        }
    }

    private fun setupAboutCard() {
        val versionName = DiagnosticsDialogHelper.getAppVersionName(this)
        val githubUrl = getString(R.string.url_github_repo)
        val websiteUrl = getString(R.string.url_website)
        val linkColor = MaterialColors.getColor(
            binding.tvAboutLinks,
            com.google.android.material.R.attr.colorPrimary
        )

        binding.tvAboutVersion.text = getString(R.string.about_app_version_prefix, versionName)
        binding.tvAboutGithub.setOnClickListener { openUrl(githubUrl) }
        binding.tvAboutWebsite.setOnClickListener { openUrl(websiteUrl) }

        val linksBuilder = SpannableStringBuilder()
        val separator = "  ·  "
        linksBuilder.appendInlineLink(getString(R.string.about_link_privacy), linkColor) {
            openUrl(getString(R.string.url_privacy_policy))
        }
        linksBuilder.append(separator)
        linksBuilder.appendInlineLink(getString(R.string.about_link_license), linkColor) {
            openUrl(getString(R.string.url_app_license))
        }
        linksBuilder.append(separator)
        linksBuilder.appendInlineLink(getString(R.string.about_link_third_party), linkColor) {
            OssLicensesMenuActivity.setActivityTitle(getString(R.string.about_link_third_party))
            startActivity(Intent(this, OssLicensesMenuActivity::class.java))
        }
        linksBuilder.append(separator)
        linksBuilder.appendInlineLink(getString(R.string.about_link_permissions_system), linkColor) {
            DiagnosticsDialogHelper.showPermissionsAndSystemDialog(
                context = this,
                repository = repository
            )
        }
        linksBuilder.append(separator)
        linksBuilder.appendInlineLink(getString(R.string.about_link_user_guide), linkColor) {
            openUrl(getString(R.string.url_user_guide))
        }

        binding.tvAboutLinks.text = linksBuilder
        binding.tvAboutLinks.movementMethod = LinkMovementMethod.getInstance()
        binding.tvAboutLinks.highlightColor = Color.TRANSPARENT

        binding.tvDevelopedBy.setTextWithBoldToken(
            text = getString(R.string.about_developed_by),
            token = "Victor Villena"
        )
    }

    private fun openUrl(url: String) {
        try {
            val uri = url.toUri()
            val finalUri = if (uri.host == "villena.github.io") {
                val appLocales = AppCompatDelegate.getApplicationLocales()
                val locale = if (!appLocales.isEmpty) {
                    appLocales[0]
                } else {
                    resources.configuration.locales[0]
                }
                val lang = if (locale?.language?.startsWith("es") == true) "es" else "en"
                val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                val theme = if (isDark) "dark" else "light"
                uri.buildUpon()
                    .appendQueryParameter("lang", lang)
                    .appendQueryParameter("theme", theme)
                    .build()
            } else {
                uri
            }
            startActivity(Intent(Intent.ACTION_VIEW, finalUri))
        } catch (_: Exception) {
            // Ignore if no browser is available
        }
    }

    private fun launchSystemAddTilePrompt() {
        val statusBarManager = getSystemService(StatusBarManager::class.java) ?: return
        statusBarManager.requestAddTileService(
            ComponentName(this, ChargeLimitTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_battery_limit),
            mainExecutor
        ) { resultCode ->
            when (resultCode) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> {
                    repository.isTileAdded = true
                    repository.requestTileRefresh()
                    updateAddTileButton()
                    Toast.makeText(this, R.string.tile_added_toast, Toast.LENGTH_SHORT).show()
                }
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                    repository.isTileAdded = true
                    repository.requestTileRefresh()
                    updateAddTileButton()
                    Toast.makeText(this, R.string.tile_already_added_toast, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showInitialStateSyncDialog() {
        if (initialSyncDialog?.isShowing == true) return
        val dialogBinding = DialogAdbSyncBinding.inflate(layoutInflater)
        initialSyncDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.adb_sync_dialog_title)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .setPositiveButton(R.string.adb_sync_dialog_confirm) { _, _ ->
                val selectedState = when (dialogBinding.adbSyncRadioGroup.checkedRadioButtonId) {
                    R.id.radioAdaptive -> BatteryOptimizationState.ADAPTIVE
                    R.id.radioOff -> BatteryOptimizationState.OFF
                    else -> BatteryOptimizationState.LIMIT_80
                }
                repository.setBatteryOptimizationState(selectedState)
                refreshUi()
            }
            .show()
    }

    private var isPowerReceiverRegistered = false
    private var isSettingsObserverRegistered = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_POWER_DISCONNECTED) {
                repository.handlePowerDisconnected()
                refreshUi()
            }
        }
    }

    private fun registerPowerReceiver() {
        if (isPowerReceiverRegistered) return
        ContextCompat.registerReceiver(
            this,
            powerReceiver,
            IntentFilter(Intent.ACTION_POWER_DISCONNECTED),
            ContextCompat.RECEIVER_EXPORTED
        )
        isPowerReceiverRegistered = true
    }

    private fun unregisterPowerReceiver() {
        if (!isPowerReceiverRegistered) return
        unregisterReceiver(powerReceiver)
        isPowerReceiverRegistered = false
    }

    private fun registerSettingsObserver() {
        if (isSettingsObserverRegistered) return
        ChargeLimitRepository.observedSettingUris().forEach { uri ->
            contentResolver.registerContentObserver(uri, false, settingsObserver)
        }
        isSettingsObserverRegistered = true
    }

    private fun unregisterSettingsObserver() {
        if (!isSettingsObserverRegistered) return
        contentResolver.unregisterContentObserver(settingsObserver)
        isSettingsObserverRegistered = false
    }
}
