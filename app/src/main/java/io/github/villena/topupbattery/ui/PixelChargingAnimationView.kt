// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.withClip
import com.google.android.material.color.MaterialColors
import io.github.villena.topupbattery.data.BatteryOptimizationState
import kotlin.math.PI
import kotlin.math.sin

/**
 * Recreation of the Pixel Settings "Charging optimization" horizontal animation:
 * - [BatteryOptimizationState.OFF]: wavy fill from 0% to 100% with a final checkmark.
 * - [BatteryOptimizationState.ADAPTIVE]: fills from 0% to 80%, pauses briefly, fills to 100%, and shows a checkmark.
 * - [BatteryOptimizationState.LIMIT_80]: fills from 0% to a fixed 80% with a wavy edge and checkmark.
 */
class PixelChargingAnimationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@PixelChargingAnimationView,
            com.google.android.material.R.attr.colorSurfaceVariant
        )
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@PixelChargingAnimationView,
            com.google.android.material.R.attr.colorPrimary
        )
    }

    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@PixelChargingAnimationView,
            com.google.android.material.R.attr.colorOnPrimary
        )
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val batteryPath = Path()
    private val wavePath = Path()
    private val checkPath = Path()
    private val batteryBounds = RectF()
    private val bodyRect = RectF()
    private val nubRect = RectF()
    private val nubRadii = FloatArray(8)
    private var bodyRight = 0f

    private var mode: BatteryOptimizationState = BatteryOptimizationState.OFF
    private var animFraction = 0f
    private var currentFillRatio = 0f
    private var currentCheckProgress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4200L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            animFraction = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setMode(newMode: BatteryOptimizationState) {
        if (mode == newMode) return
        mode = newMode
        animator.cancel()
        animFraction = 0f
        updateAnimationState()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimationState()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimationState()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        updateAnimationState()
    }

    private fun updateAnimationState() {
        val shouldAnimate = isAttachedToWindow &&
            isShown &&
            windowVisibility == VISIBLE &&
            ValueAnimator.areAnimatorsEnabled()
        if (shouldAnimate) {
            if (!animator.isStarted) {
                animator.start()
            }
        } else {
            animator.cancel()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGeometry(w, h)
    }

    private fun rebuildGeometry(w: Int, h: Int) {
        batteryPath.reset()
        val availW = (w - paddingLeft - paddingRight).coerceAtLeast(1).toFloat()
        val availH = (h - paddingTop - paddingBottom).coerceAtLeast(1).toFloat()

        // Pixel Settings-style horizontal aspect ratio (~1.85 : 1)
        val aspect = 1.85f
        val drawnH = minOf(availH, availW / aspect)
        val drawnW = drawnH * aspect

        val left = paddingLeft + (availW - drawnW) / 2f
        val top = paddingTop + (availH - drawnH) / 2f
        val totalRight = left + drawnW
        val bottom = top + drawnH

        val nubWidth = drawnW * 0.065f
        val nubOverlap = drawnW * 0.015f
        bodyRight = totalRight - nubWidth + nubOverlap

        batteryBounds.set(left, top, totalRight, bottom)

        val bodyRadius = drawnH * 0.20f
        bodyRect.set(left, top, bodyRight, bottom)
        batteryPath.addRoundRect(bodyRect, bodyRadius, bodyRadius, Path.Direction.CW)

        val nubHeight = drawnH * 0.34f
        val nubTop = top + (drawnH - nubHeight) / 2f
        val nubRadius = nubWidth * 0.45f
        nubRect.set(bodyRight - nubOverlap, nubTop, totalRight, nubTop + nubHeight)
        nubRadii[2] = nubRadius
        nubRadii[3] = nubRadius
        nubRadii[4] = nubRadius
        nubRadii[5] = nubRadius
        batteryPath.addRoundRect(nubRect, nubRadii, Path.Direction.CW)

        checkPaint.strokeWidth = drawnH * 0.07f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (batteryBounds.isEmpty) return

        canvas.drawPath(batteryPath, trackPaint)

        computeAnimationValues()
        val fillRatio = currentFillRatio
        val checkProgress = currentCheckProgress

        if (fillRatio > 0f) {
            canvas.withClip(batteryPath) {
                val totalW = batteryBounds.width()
                val targetX = batteryBounds.left + totalW * fillRatio

                if (fillRatio >= 0.995f) {
                    drawRect(batteryBounds, fillPaint)
                } else {
                    buildWaveFillPath(targetX)
                    drawPath(wavePath, fillPaint)
                }
            }
        }

        if (checkProgress > 0f) {
            drawCheckmark(canvas, checkProgress)
        }
    }

    private fun computeAnimationValues() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            currentFillRatio = if (mode == BatteryOptimizationState.LIMIT_80) 0.78f else 1f
            currentCheckProgress = 1f
            return
        }
        val t = animFraction
        when (mode) {
            BatteryOptimizationState.OFF -> {
                currentFillRatio = when {
                    t < 0.50f -> easeInOut(t / 0.50f)
                    t < 0.92f -> 1f
                    else -> 1f - (t - 0.92f) / 0.08f
                }
                currentCheckProgress = when {
                    t in 0.52f..0.64f -> easeInOut((t - 0.52f) / 0.12f)
                    t in 0.64f..0.90f -> 1f
                    else -> 0f
                }
            }
            BatteryOptimizationState.ADAPTIVE -> {
                currentFillRatio = when {
                    t < 0.28f -> 0.78f * easeInOut(t / 0.28f)
                    t < 0.44f -> 0.78f
                    t < 0.64f -> 0.78f + 0.22f * easeInOut((t - 0.44f) / 0.20f)
                    t < 0.92f -> 1f
                    else -> 1f - (t - 0.92f) / 0.08f
                }
                currentCheckProgress = when {
                    t in 0.66f..0.76f -> easeInOut((t - 0.66f) / 0.10f)
                    t in 0.76f..0.90f -> 1f
                    else -> 0f
                }
            }
            BatteryOptimizationState.LIMIT_80 -> {
                currentFillRatio = when {
                    t < 0.42f -> 0.78f * easeInOut(t / 0.42f)
                    t < 0.92f -> 0.78f
                    else -> 0.78f * (1f - (t - 0.92f) / 0.08f)
                }
                currentCheckProgress = when {
                    t in 0.46f..0.58f -> easeInOut((t - 0.46f) / 0.12f)
                    t in 0.58f..0.90f -> 1f
                    else -> 0f
                }
            }
        }
    }

    private fun buildWaveFillPath(edgeX: Float) {
        wavePath.reset()
        val top = batteryBounds.top
        val bottom = batteryBounds.bottom
        val height = batteryBounds.height()
        val amplitude = (height * 0.035f).coerceAtLeast(3f)
        val phase = animFraction * (4f * PI.toFloat())
        val cycles = 2.5f

        wavePath.moveTo(batteryBounds.left, top)
        val steps = 28
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val y = top + height * frac
            val waveOffset = amplitude * sin(frac * cycles * 2f * PI.toFloat() + phase)
            wavePath.lineTo(edgeX + waveOffset, y)
        }
        wavePath.lineTo(batteryBounds.left, bottom)
        wavePath.close()
    }

    private fun drawCheckmark(canvas: Canvas, progress: Float) {
        val centerX = if (mode == BatteryOptimizationState.LIMIT_80) {
            batteryBounds.left + (bodyRight - batteryBounds.left) * 0.44f
        } else {
            (batteryBounds.left + bodyRight) / 2f
        }
        val centerY = batteryBounds.centerY()
        val size = batteryBounds.height() * 0.24f

        BatteryCanvasUtils.populateCheckmarkPath(checkPath, centerX, centerY, size, progress)
        canvas.drawPath(checkPath, checkPaint)
    }

    private fun easeInOut(x: Float): Float = BatteryCanvasUtils.easeInOut(x)
}
