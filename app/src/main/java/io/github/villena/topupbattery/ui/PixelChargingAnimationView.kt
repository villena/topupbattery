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
    private var bodyRight = 0f

    private var mode: BatteryOptimizationState = BatteryOptimizationState.OFF
    private var animFraction = 0f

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
        if (isAttachedToWindow) {
            animator.cancel()
            animFraction = 0f
            animator.start()
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) {
            animator.start()
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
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
        batteryPath.addRoundRect(
            RectF(left, top, bodyRight, bottom),
            bodyRadius,
            bodyRadius,
            Path.Direction.CW
        )

        val nubHeight = drawnH * 0.34f
        val nubTop = top + (drawnH - nubHeight) / 2f
        val nubRadius = nubWidth * 0.45f
        batteryPath.addRoundRect(
            RectF(bodyRight - nubOverlap, nubTop, totalRight, nubTop + nubHeight),
            floatArrayOf(0f, 0f, nubRadius, nubRadius, nubRadius, nubRadius, 0f, 0f),
            Path.Direction.CW
        )

        checkPaint.strokeWidth = drawnH * 0.07f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (batteryBounds.isEmpty) return

        canvas.drawPath(batteryPath, trackPaint)

        val (fillRatio, checkProgress) = computeAnimationValues()

        if (fillRatio > 0f) {
            canvas.save()
            canvas.clipPath(batteryPath)

            val totalW = batteryBounds.width()
            val targetX = batteryBounds.left + totalW * fillRatio

            if (fillRatio >= 0.995f) {
                canvas.drawRect(batteryBounds, fillPaint)
            } else {
                buildWaveFillPath(targetX)
                canvas.drawPath(wavePath, fillPaint)
            }
            canvas.restore()
        }

        if (checkProgress > 0f) {
            drawCheckmark(canvas, checkProgress)
        }
    }

    private fun computeAnimationValues(): Pair<Float, Float> {
        val t = animFraction
        return when (mode) {
            BatteryOptimizationState.OFF -> {
                val fill = when {
                    t < 0.50f -> easeInOut(t / 0.50f)
                    t < 0.92f -> 1f
                    else -> 1f - (t - 0.92f) / 0.08f
                }
                val check = when {
                    t in 0.52f..0.64f -> easeInOut((t - 0.52f) / 0.12f)
                    t in 0.64f..0.90f -> 1f
                    else -> 0f
                }
                fill to check
            }
            BatteryOptimizationState.ADAPTIVE -> {
                val fill = when {
                    t < 0.28f -> 0.78f * easeInOut(t / 0.28f)
                    t < 0.44f -> 0.78f
                    t < 0.64f -> 0.78f + 0.22f * easeInOut((t - 0.44f) / 0.20f)
                    t < 0.92f -> 1f
                    else -> 1f - (t - 0.92f) / 0.08f
                }
                val check = when {
                    t in 0.66f..0.76f -> easeInOut((t - 0.66f) / 0.10f)
                    t in 0.76f..0.90f -> 1f
                    else -> 0f
                }
                fill to check
            }
            BatteryOptimizationState.LIMIT_80 -> {
                val fill = when {
                    t < 0.42f -> 0.78f * easeInOut(t / 0.42f)
                    t < 0.92f -> 0.78f
                    else -> 0.78f * (1f - (t - 0.92f) / 0.08f)
                }
                val check = when {
                    t in 0.46f..0.58f -> easeInOut((t - 0.46f) / 0.12f)
                    t in 0.58f..0.90f -> 1f
                    else -> 0f
                }
                fill to check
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

        val startX = centerX - size * 0.55f
        val startY = centerY + size * 0.05f
        val midX = centerX - size * 0.12f
        val midY = centerY + size * 0.48f
        val endX = centerX + size * 0.65f
        val endY = centerY - size * 0.42f

        checkPath.reset()
        checkPath.moveTo(startX, startY)
        if (progress <= 0.4f) {
            val seg = progress / 0.4f
            checkPath.lineTo(
                startX + (midX - startX) * seg,
                startY + (midY - startY) * seg
            )
        } else {
            val seg = (progress - 0.4f) / 0.6f
            checkPath.lineTo(midX, midY)
            checkPath.lineTo(
                midX + (endX - midX) * seg,
                midY + (endY - midY) * seg
            )
        }
        canvas.drawPath(checkPath, checkPaint)
    }

    private fun easeInOut(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }
}
