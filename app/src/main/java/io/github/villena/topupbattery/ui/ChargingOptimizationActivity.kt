// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.BatteryOptimizationState
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.databinding.ActivityChargingOptimizationBinding

class ChargingOptimizationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChargingOptimizationBinding
    private lateinit var repository: ChargeLimitRepository
    private var isUpdatingUi = false
    private var isWarningExpanded = false
    private var lastEnabledMode: BatteryOptimizationState = BatteryOptimizationState.LIMIT_80

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityChargingOptimizationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()

        repository = ChargeLimitRepository.getInstance(applicationContext)
        if (!repository.hasWriteSecureSettings()) {
            startActivity(android.content.Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding.btnBack.setOnClickListener { finish() }

        binding.cardOverrideWarning.setOnClickListener {
            animateNextStateChange()
            isWarningExpanded = !isWarningExpanded
            binding.tvOverrideWarning.visibility =
                if (isWarningExpanded) View.VISIBLE else View.GONE
            binding.ivOverrideChevron.animate()
                .rotation(if (isWarningExpanded) 180f else 0f)
                .setDuration(200L)
                .start()
        }

        binding.cardMasterSwitch.setOnClickListener {
            binding.switchUseOptimization.toggle()
        }

        binding.switchUseOptimization.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingUi) return@setOnCheckedChangeListener
            animateNextStateChange()
            val target = if (isChecked) lastEnabledMode else BatteryOptimizationState.OFF
            repository.setBatteryOptimizationState(target)
            renderState()
        }

        binding.rowAdaptive.setOnClickListener {
            if (!binding.switchUseOptimization.isChecked) return@setOnClickListener
            animateNextStateChange()
            lastEnabledMode = BatteryOptimizationState.ADAPTIVE
            repository.setBatteryOptimizationState(BatteryOptimizationState.ADAPTIVE)
            renderState()
        }

        binding.rowLimit80.setOnClickListener {
            if (!binding.switchUseOptimization.isChecked) return@setOnClickListener
            animateNextStateChange()
            lastEnabledMode = BatteryOptimizationState.LIMIT_80
            repository.setBatteryOptimizationState(BatteryOptimizationState.LIMIT_80)
            renderState()
        }

        binding.cardKeepAdaptive.setOnClickListener {
            if (!binding.switchKeepAdaptive.isEnabled) return@setOnClickListener
            binding.switchKeepAdaptive.toggle()
        }

        binding.switchKeepAdaptive.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingUi) return@setOnCheckedChangeListener
            animateNextStateChange()
            repository.useAdaptiveDuringOverride = isChecked
            renderState()
        }

        renderState()
    }

    override fun onResume() {
        super.onResume()
        renderState()
    }

    private fun animateNextStateChange() {
        TransitionManager.beginDelayedTransition(
            binding.contentContainer,
            AutoTransition().setDuration(220L)
        )
    }

    private fun applySystemBarInsets() {
        val root = binding.root
        val initialTop = root.paddingTop
        val initialBottom = root.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
            val bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                top = initialTop + bars.top,
                bottom = initialBottom + bars.bottom
            )
            windowInsets
        }
    }

    private fun renderState() {
        val currentState = repository.getBatteryOptimizationState()
        val isEnabled = currentState != BatteryOptimizationState.OFF
        if (isEnabled) {
            lastEnabledMode = currentState
        }

        binding.batteryIllustration.setMode(currentState)

        isUpdatingUi = true
        binding.switchUseOptimization.isChecked = isEnabled
        binding.switchUseOptimization.setThumbIconResource(
            if (isEnabled) R.drawable.ic_switch_check else R.drawable.ic_switch_close
        )
        binding.cardMasterSwitch.setCardBackgroundColor(
            MaterialColors.getColor(
                binding.cardMasterSwitch,
                if (isEnabled) {
                    com.google.android.material.R.attr.colorPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorSurfaceContainerHighest
                }
            )
        )
        binding.tvMasterSwitchTitle.setTextColor(
            MaterialColors.getColor(
                binding.tvMasterSwitchTitle,
                if (isEnabled) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurface
                }
            )
        )
        binding.radioAdaptive.isChecked = isEnabled && currentState == BatteryOptimizationState.ADAPTIVE
        binding.radioLimit80.isChecked = isEnabled && currentState == BatteryOptimizationState.LIMIT_80
        val keepAdaptive = repository.useAdaptiveDuringOverride
        binding.switchKeepAdaptive.isChecked = keepAdaptive
        binding.switchKeepAdaptive.setThumbIconResource(
            if (keepAdaptive) R.drawable.ic_switch_check else R.drawable.ic_switch_close
        )
        binding.tvKeepAdaptiveSummary.setText(
            if (keepAdaptive) {
                R.string.switch_keep_adaptive_summary_on
            } else {
                R.string.switch_keep_adaptive_summary
            }
        )
        isUpdatingUi = false

        val canToggleKeepAdaptive =
            repository.isOneTime100Active || currentState == BatteryOptimizationState.LIMIT_80
        binding.cardKeepAdaptive.isEnabled = canToggleKeepAdaptive
        binding.switchKeepAdaptive.isEnabled = canToggleKeepAdaptive
        binding.cardKeepAdaptive.alpha = if (canToggleKeepAdaptive) 1f else 0.6f

        binding.cardOptions.visibility = if (isEnabled) View.VISIBLE else View.GONE
        binding.rowAdaptive.isEnabled = isEnabled
        binding.rowLimit80.isEnabled = isEnabled
        val isOverrideActive = repository.isOneTime100Active
        if (!isOverrideActive) {
            isWarningExpanded = false
            binding.ivOverrideChevron.rotation = 0f
        }
        binding.cardOverrideWarning.visibility = if (isOverrideActive) View.VISIBLE else View.GONE
        binding.tvOverrideWarning.visibility =
            if (isOverrideActive && isWarningExpanded) View.VISIBLE else View.GONE
    }
}
