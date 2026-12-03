// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ImageSpan
import android.text.style.TypefaceSpan
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
import io.github.villena.topupbattery.shizuku.ShizukuPermissionHelper
import io.github.villena.topupbattery.tile.ChargeLimitTileService
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: ChargeLimitRepository
    private var initialSyncDialog: AlertDialog? = null

    private val adbCommand: String by lazy {
        "adb shell pm grant $packageName ${Manifest.permission.WRITE_SECURE_SETTINGS}"
    }

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            repository.checkAndHandleExternalChange()
            refreshUi()
        }
    }

    private val permissionPollHandler = Handler(Looper.getMainLooper())
    private val permissionPollRunnable = object : Runnable {
        override fun run() {
            if (repository.hasWriteSecureSettings()) {
                refreshUi()
            } else {
                permissionPollHandler.postDelayed(this, PERMISSION_POLL_INTERVAL_MS)
            }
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

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { updateShizukuUi() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread { updateShizukuUi() }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            runOnUiThread {
                if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE &&
                    grantResult == PackageManager.PERMISSION_GRANTED
                ) {
                    grantPermissionViaShizuku()
                } else {
                    updateShizukuUi()
                }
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

        repository = ChargeLimitRepository(applicationContext)
        NotificationHelper.ensureChannels(this)

        setupThemeToggle()
        setupListeners()
        registerShizukuListeners()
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
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        TopUpBatteryApp.pendingTransitionBitmap = bitmap
    }

    private fun playPendingThemeTransition() {
        val bitmap = TopUpBatteryApp.pendingTransitionBitmap ?: return
        TopUpBatteryApp.pendingTransitionBitmap = null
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
        registerSettingsObserver()
        refreshUi()
        if (!repository.hasWriteSecureSettings()) {
            startPermissionPolling()
        }
    }

    override fun onPause() {
        stopPermissionPolling()
        unregisterSettingsObserver()
        super.onPause()
    }

    override fun onDestroy() {
        unregisterShizukuListeners()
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

    private fun setupListeners() {
        binding.tvAdbCommand.text = adbCommand

        binding.switchKeepAdaptive.setOnCheckedChangeListener { buttonView, isChecked ->
            if (buttonView.isPressed) {
                repository.useAdaptiveDuringOverride = isChecked
            }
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
            when {
                !ShizukuPermissionHelper.isShizukuInstalled(this) -> {
                    openShizukuInPlayStore()
                }
                !ShizukuPermissionHelper.isShizukuRunning() -> {
                    openShizukuApp()
                }
                !ShizukuPermissionHelper.hasShizukuPermission() -> {
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
                }
                else -> {
                    grantPermissionViaShizuku()
                }
            }
        }

        binding.btnCopyAdb.setOnClickListener {
            val clipboard = getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("ADB Command", adbCommand))
        }

        binding.btnAcceptWelcome.setOnClickListener {
            repository.hasAcceptedWelcome = true
            refreshUi()
        }

        binding.cardChargingOptimization.setOnClickListener {
            startActivity(Intent(this, ChargingOptimizationActivity::class.java))
        }

        setupAboutCard()
    }

    private fun refreshUi() {
        updateAddTileButton()

        val hasPermission = repository.syncPermissionState()
        if (hasPermission) {
            stopPermissionPolling()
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
                updateShizukuUi()
            }
            return
        }

        if (repository.needsInitialStateSync()) {
            showInitialStateSyncDialog()
        }

        val currentMode = repository.getBatteryOptimizationState()
        binding.tvChargingOptMode.text = when {
            repository.isOneTime100Active -> {
                val baseModeLabel = getString(
                    if (currentMode == BatteryOptimizationState.ADAPTIVE) {
                        R.string.charging_opt_adaptive_title
                    } else {
                        R.string.charging_opt_mode_off
                    }
                )
                getString(
                    R.string.charging_opt_mode_hours,
                    baseModeLabel,
                    NotificationHelper.formatRemainingHours(repository.overrideDeadlineMillis)
                )
            }
            currentMode == BatteryOptimizationState.LIMIT_80 ->
                getString(R.string.charging_opt_limit_80_title)
            currentMode == BatteryOptimizationState.ADAPTIVE ->
                getString(R.string.charging_opt_adaptive_title)
            else -> getString(R.string.charging_opt_mode_off)
        }
        binding.switchKeepAdaptive.isChecked = repository.useAdaptiveDuringOverride
        binding.switchKeepAdaptive.isEnabled =
            repository.isOneTime100Active || currentMode == BatteryOptimizationState.LIMIT_80

        when {
            repository.isOneTime100Active -> {
                binding.batteryIllustration.setState(BatteryIllustrationView.State.ONE_TIME_100)
                val remaining = NotificationHelper.formatRemainingTime(
                    this,
                    repository.overrideDeadlineMillis
                )
                binding.tvStatusTitle.setText(R.string.status_title_one_time_100)
                binding.tvStatusDescription.text =
                    getString(R.string.status_desc_one_time_100, remaining)
                binding.btnPrimaryAction.setText(R.string.btn_cancel_100_24h)
                applyPrimaryButtonColors(
                    bgColor = ContextCompat.getColor(this, R.color.btn_soft_red_bg),
                    fgColor = ContextCompat.getColor(this, R.color.btn_soft_red_fg)
                )
                binding.btnPrimaryAction.setOnClickListener {
                    (binding.root.getChildAt(0) as? ViewGroup)?.let { container ->
                        TransitionManager.beginDelayedTransition(
                            container,
                            AutoTransition().setDuration(200L)
                        )
                    }
                    repository.cancelOneTime100Override()
                    refreshUi()
                }
            }
            currentMode == BatteryOptimizationState.LIMIT_80 -> {
                binding.batteryIllustration.setState(BatteryIllustrationView.State.LIMIT_80)
                binding.tvStatusTitle.setText(R.string.status_title_limit_80)
                binding.tvStatusDescription.setText(R.string.status_desc_limit_80)
                binding.btnPrimaryAction.setText(R.string.btn_start_100_24h)
                applyPrimaryButtonColors(
                    bgColor = ContextCompat.getColor(this, R.color.btn_soft_green_bg),
                    fgColor = ContextCompat.getColor(this, R.color.btn_soft_green_fg)
                )
                binding.btnPrimaryAction.setOnClickListener {
                    (binding.root.getChildAt(0) as? ViewGroup)?.let { container ->
                        TransitionManager.beginDelayedTransition(
                            container,
                            AutoTransition().setDuration(200L)
                        )
                    }
                    requestNotificationsIfNeeded()
                    repository.startOneTime100Override()
                    refreshUi()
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

    private fun applyPrimaryButtonColors(bgColor: Int, fgColor: Int) {
        binding.btnPrimaryAction.backgroundTintList = ColorStateList.valueOf(bgColor)
        binding.btnPrimaryAction.setTextColor(fgColor)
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

    private fun getAppVersionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.0"
    } catch (_: Exception) {
        "1.0.0"
    }

    private fun setupAboutCard() {
        val versionName = getAppVersionName()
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
        appendInlineLink(linksBuilder, getString(R.string.about_link_privacy), linkColor) {
            openUrl(getString(R.string.url_privacy_policy))
        }
        linksBuilder.append(separator)
        appendInlineLink(linksBuilder, getString(R.string.about_link_license), linkColor) {
            openUrl(getString(R.string.url_app_license))
        }
        linksBuilder.append(separator)
        appendInlineLink(linksBuilder, getString(R.string.about_link_third_party), linkColor) {
            OssLicensesMenuActivity.setActivityTitle(getString(R.string.about_link_third_party))
            startActivity(Intent(this, OssLicensesMenuActivity::class.java))
        }
        linksBuilder.append(separator)
        appendInlineLink(linksBuilder, getString(R.string.about_link_permissions_system), linkColor) {
            showPermissionsAndSystemDialog()
        }

        binding.tvAboutLinks.text = linksBuilder
        binding.tvAboutLinks.movementMethod = LinkMovementMethod.getInstance()
        binding.tvAboutLinks.highlightColor = Color.TRANSPARENT

        val devText = getString(R.string.about_developed_by)
        val devName = "Victor Villena"
        val devStart = devText.indexOf(devName)
        if (devStart >= 0) {
            val boldTypeface = Typeface.create(binding.tvDevelopedBy.typeface, 700, false)
            binding.tvDevelopedBy.text = SpannableStringBuilder(devText).apply {
                setSpan(
                    TypefaceSpan(boldTypeface),
                    devStart,
                    devStart + devName.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }

    private fun appendInlineLink(
        builder: SpannableStringBuilder,
        label: String,
        linkColor: Int,
        onClick: () -> Unit
    ) {
        val start = builder.length
        builder.append(label)
        builder.setSpan(
            object : ClickableSpan() {
                override fun onClick(widget: View) = onClick()
                override fun updateDrawState(ds: TextPaint) {
                    ds.color = linkColor
                    ds.isUnderlineText = false
                }
            },
            start,
            builder.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            // Ignore if no browser is available
        }
    }

    private fun showPermissionsAndSystemDialog() {
        val writeSecure = if (repository.hasWriteSecureSettings()) {
            getString(R.string.about_perm_granted)
        } else {
            getString(R.string.about_perm_denied)
        }
        val postNotifs = if (NotificationHelper.hasPostNotificationsPermission(this)) {
            getString(R.string.about_perm_granted)
        } else {
            getString(R.string.about_perm_denied)
        }
        val shizukuStatus = when {
            !ShizukuPermissionHelper.isShizukuInstalled(this) ->
                getString(R.string.about_shizuku_not_installed)
            !ShizukuPermissionHelper.isShizukuRunning() ->
                getString(R.string.about_shizuku_not_running)
            ShizukuPermissionHelper.hasShizukuPermission() ->
                getString(R.string.about_perm_granted)
            else ->
                getString(R.string.about_perm_denied)
        }
        val mode = repository.getBatteryOptimizationState().name

        val message = getString(
            R.string.about_permissions_system_message,
            Build.MODEL,
            Build.MANUFACTURER,
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            writeSecure,
            postNotifs,
            shizukuStatus,
            mode
        )

        val diagnosticText = buildDiagnosticReport(mode = mode)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.about_link_permissions_system)
            .setMessage(message)
            .setNegativeButton(R.string.about_btn_copy_diagnostic) { _, _ ->
                val clipboard = getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(
                    ClipData.newPlainText("TopUp Diagnostic Info", diagnosticText)
                )
            }
            .setNeutralButton(R.string.about_btn_app_settings) { _, _ ->
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null)
                    )
                )
            }
            .setPositiveButton(R.string.about_btn_close, null)
            .show()
    }

    private fun buildDiagnosticReport(mode: String): String {
        val versionCode = try {
            packageManager.getPackageInfo(packageName, 0).longVersionCode
        } catch (_: Exception) {
            0L
        }
        val writeSecure = if (repository.hasWriteSecureSettings()) "Granted" else "Not granted"
        val postNotifs = if (NotificationHelper.hasPostNotificationsPermission(this)) {
            "Granted"
        } else {
            "Not granted"
        }
        val shizukuStatus = when {
            !ShizukuPermissionHelper.isShizukuInstalled(this) -> "Not installed"
            !ShizukuPermissionHelper.isShizukuRunning() -> "Unavailable (service inactive)"
            ShizukuPermissionHelper.hasShizukuPermission() -> "Granted"
            else -> "Not granted"
        }
        val rawChargeOpt = repository.getChargeOptimizationMode()
        val rawAdaptive = repository.isAdaptiveChargingEnabled()
        val deadlineInfo = if (repository.isOneTime100Active) {
            val remainingMin = ((repository.overrideDeadlineMillis - System.currentTimeMillis())
                .coerceAtLeast(0L) / 60_000L)
            "Active (${remainingMin} min remaining)"
        } else {
            "Inactive"
        }

        return buildString {
            appendLine("=== TopUp Battery Diagnostic ===")
            appendLine("App: $packageName v${getAppVersionName()} ($versionCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Security patch: ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine()
            appendLine("Permissions:")
            appendLine("- WRITE_SECURE_SETTINGS: $writeSecure")
            appendLine("- POST_NOTIFICATIONS: $postNotifs")
            appendLine("- Shizuku: $shizukuStatus")
            appendLine()
            appendLine("Battery & app state:")
            appendLine("- Detected mode: $mode")
            appendLine("- charge_optimization_mode: $rawChargeOpt")
            appendLine("- adaptive_charging_enabled: $rawAdaptive")
            appendLine("- One-time 100% charge: $deadlineInfo")
            appendLine("- Keep Adaptive Charging: ${repository.useAdaptiveDuringOverride}")
            append("- Tile added: ${repository.isTileAdded}")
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

    private fun grantPermissionViaShizuku() {
        val result = ShizukuPermissionHelper.grantWriteSecureSettings(this)
        result.onSuccess {
            Toast.makeText(this, R.string.grant_success_toast, Toast.LENGTH_SHORT).show()
            repository.requestTileRefresh()
            refreshUi()
        }.onFailure { error ->
            Toast.makeText(
                this,
                getString(R.string.grant_error_toast, error.localizedMessage ?: "Error"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openShizukuInPlayStore() {
        val pkg = ShizukuPermissionHelper.SHIZUKU_PACKAGE_NAME
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
        if (marketIntent.resolveActivity(packageManager) != null) {
            startActivity(marketIntent)
        } else {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
                )
            )
        }
    }

    private fun updateShizukuUi() {
        val isInstalled = ShizukuPermissionHelper.isShizukuInstalled(this)
        val isRunning = ShizukuPermissionHelper.isShizukuRunning()
        val hasShizukuPerm = ShizukuPermissionHelper.hasShizukuPermission()

        binding.tvShizukuStatus.setText(
            when {
                !isInstalled -> R.string.shizuku_status_not_installed
                !isRunning -> R.string.shizuku_status_not_running
                hasShizukuPerm -> R.string.shizuku_status_ready
                else -> R.string.shizuku_status_need_auth
            }
        )

        when {
            !isInstalled -> {
                binding.btnGrantShizuku.setText(R.string.btn_install_shizuku)
            }
            !isRunning -> {
                binding.btnGrantShizuku.setText(R.string.btn_open_shizuku)
            }
            else -> {
                binding.btnGrantShizuku.setText(R.string.btn_grant_shizuku)
            }
        }
        binding.btnGrantShizuku.isEnabled = true
    }

    private fun openShizukuApp() {
        val launchIntent = packageManager.getLaunchIntentForPackage(
            ShizukuPermissionHelper.SHIZUKU_PACKAGE_NAME
        )
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            openShizukuInPlayStore()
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

    private fun startPermissionPolling() {
        permissionPollHandler.removeCallbacks(permissionPollRunnable)
        permissionPollHandler.postDelayed(permissionPollRunnable, PERMISSION_POLL_INTERVAL_MS)
    }

    private fun stopPermissionPolling() {
        permissionPollHandler.removeCallbacks(permissionPollRunnable)
    }

    private fun registerSettingsObserver() {
        val modeUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_CHARGE_OPTIMIZATION_MODE)
        val adaptiveUri = Settings.Secure.getUriFor(ChargeLimitRepository.SETTING_ADAPTIVE_CHARGING_ENABLED)
        contentResolver.registerContentObserver(modeUri, false, settingsObserver)
        contentResolver.registerContentObserver(adaptiveUri, false, settingsObserver)
    }

    private fun unregisterSettingsObserver() {
        contentResolver.unregisterContentObserver(settingsObserver)
    }

    private fun registerShizukuListeners() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
    }

    private fun unregisterShizukuListeners() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
    }

    companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
        private const val PERMISSION_POLL_INTERVAL_MS = 1000L
    }
}
