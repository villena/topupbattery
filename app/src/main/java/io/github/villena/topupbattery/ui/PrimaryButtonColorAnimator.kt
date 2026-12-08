// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton

class PrimaryButtonColorAnimator {

    private var currentBgColor: Int? = null
    private var currentFgColor: Int? = null
    private var animator: ValueAnimator? = null

    fun applyColors(
        button: MaterialButton,
        bgColor: Int,
        fgColor: Int,
        animate: Boolean
    ) {
        val startBg = currentBgColor
        val startFg = currentFgColor
        animator?.cancel()
        if (animate && startBg != null && startFg != null &&
            (startBg != bgColor || startFg != fgColor)
        ) {
            val evaluator = ArgbEvaluator()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = TRANSITION_DURATION_MS
                addUpdateListener { anim ->
                    val fraction = anim.animatedFraction
                    val curBg = evaluator.evaluate(fraction, startBg, bgColor) as Int
                    val curFg = evaluator.evaluate(fraction, startFg, fgColor) as Int
                    setButtonColors(button, curBg, curFg)
                }
                start()
            }
        } else {
            setButtonColors(button, bgColor, fgColor)
        }
        currentBgColor = bgColor
        currentFgColor = fgColor
    }

    fun cancel() {
        animator?.cancel()
    }

    private fun setButtonColors(button: MaterialButton, bgColor: Int, fgColor: Int) {
        button.backgroundTintList = ColorStateList.valueOf(bgColor)
        val fgStateList = ColorStateList.valueOf(fgColor)
        button.setTextColor(fgStateList)
        button.iconTint = fgStateList
    }

    private companion object {
        const val TRANSITION_DURATION_MS = 220L
    }
}
