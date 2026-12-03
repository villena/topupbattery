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
import com.google.android.material.color.DynamicColors
import io.github.villena.topupbattery.R
import io.github.villena.topupbattery.data.BatteryOptimizationState
import io.github.villena.topupbattery.data.ChargeLimitRepository
import io.github.villena.topupbattery.databinding.ActivityChargingOptimizationBinding

class ChargingOptimizationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChargingOptimizationBinding
    private lateinit var repository: ChargeLimitRepository
    private var isUpdatingUi = false
    private var lastEnabledMode: BatteryOptimizationState = BatteryOptimizationState.LIMIT_80

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivityIfAvailable(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        binding = ActivityChargingOptimizationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()

        repository = ChargeLimitRepository(applicationContext)

        binding.btnBack.setOnClickListener { finish() }

        binding.cardMasterSwitch.setOnClickListener {
            binding.switchUseOptimization.toggle()
        }

        binding.switchUseOptimization.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingUi) return@setOnCheckedChangeListener
            val target = if (isChecked) lastEnabledMode else BatteryOptimizationState.OFF
            repository.setBatteryOptimizationState(target)
            renderState()
        }

        binding.rowAdaptive.setOnClickListener {
            if (!binding.switchUseOptimization.isChecked) return@setOnClickListener
            lastEnabledMode = BatteryOptimizationState.ADAPTIVE
            repository.setBatteryOptimizationState(BatteryOptimizationState.ADAPTIVE)
            renderState()
        }

        binding.rowLimit80.setOnClickListener {
            if (!binding.switchUseOptimization.isChecked) return@setOnClickListener
            lastEnabledMode = BatteryOptimizationState.LIMIT_80
            repository.setBatteryOptimizationState(BatteryOptimizationState.LIMIT_80)
            renderState()
        }

        renderState()
    }

    override fun onResume() {
        super.onResume()
        renderState()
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
        binding.radioAdaptive.isChecked = isEnabled && currentState == BatteryOptimizationState.ADAPTIVE
        binding.radioLimit80.isChecked = isEnabled && currentState == BatteryOptimizationState.LIMIT_80
        isUpdatingUi = false

        binding.cardOptions.visibility = if (isEnabled) View.VISIBLE else View.GONE
        binding.rowAdaptive.isEnabled = isEnabled
        binding.rowLimit80.isEnabled = isEnabled
        binding.tvOverrideWarning.visibility =
            if (repository.isOneTime100Active) View.VISIBLE else View.GONE
    }
}
