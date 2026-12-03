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
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import io.github.villena.topupbattery.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pixel Settings-style vector battery illustration, reactive to charging state:
 * - [State.DISABLED]: static empty outline.
 * - [State.LIMIT_80]: bottom 80% in system accent color with an animated wavy top edge.
 * - [State.ONE_TIME_100]: wavy bottom 80% in system accent color + wavy top 20% animating in green to 100%, with a final checkmark and pause before restarting.
 */
class BatteryIllustrationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class State {
        DISABLED,
        LIMIT_80,
        ONE_TIME_100
    }

    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@BatteryIllustrationView,
            com.google.android.material.R.attr.colorSurfaceVariant
        )
    }

    private val fill80Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@BatteryIllustrationView,
            com.google.android.material.R.attr.colorPrimary
        )
    }

    private val fillTopUpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.battery_fill_topup)
    }

    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(
            this@BatteryIllustrationView,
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
    private var splitY = 0f

    private var state: State = State.DISABLED
    private var animFraction = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 3200L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            animFraction = anim.animatedValue as Float
            invalidate()
        }
    }

    fun setState(newState: State) {
        if (state == newState) return
        state = newState
        if (newState == State.ONE_TIME_100) {
            animator.cancel()
            animFraction = 0f
        }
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

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildBatteryGeometry(w, h)
    }

    private fun rebuildBatteryGeometry(w: Int, h: Int) {
        batteryPath.reset()
        val availW = (w - paddingLeft - paddingRight).coerceAtLeast(1).toFloat()
        val availH = (h - paddingTop - paddingBottom).coerceAtLeast(1).toFloat()

        // Same proportions as the app icon (32 x 56 in a 108 x 108 viewport)
        val scale = minOf(availW / DESIGN_WIDTH, availH / DESIGN_HEIGHT)
        val drawnW = DESIGN_WIDTH * scale
        val drawnH = DESIGN_HEIGHT * scale

        val left = paddingLeft + (availW - drawnW) / 2f
        val top = paddingTop + (availH - drawnH) / 2f
        val right = left + drawnW
        val bottom = top + drawnH

        batteryBounds.set(left, top, right, bottom)
        splitY = top + SPLIT_Y_RATIO * drawnH

        // Top terminal (x: 8..24, y: 0..6, rounded top corners)
        val terminalRect = RectF(
            left + 8f * scale,
            top,
            left + 24f * scale,
            top + 6f * scale
        )
        val terminalRadius = 2f * scale
        batteryPath.addRoundRect(
            terminalRect,
            floatArrayOf(
                terminalRadius, terminalRadius,
                terminalRadius, terminalRadius,
                0f, 0f,
                0f, 0f
            ),
            Path.Direction.CW
        )

        // Main body (x: 0..32, y: 5..56, radius 6)
        val bodyRect = RectF(
            left,
            top + 5f * scale,
            right,
            bottom
        )
        val bodyRadius = 6f * scale
        batteryPath.addRoundRect(bodyRect, bodyRadius, bodyRadius, Path.Direction.CW)

        checkPaint.strokeWidth = drawnW * 0.11f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (batteryBounds.isEmpty) return

        canvas.save()
        canvas.clipPath(batteryPath)

        // Empty / disabled base
        canvas.drawRect(batteryBounds, emptyPaint)

        val waveAmplitude = (batteryBounds.width() * 0.045f).coerceAtLeast(2.5f)
        val wavePhase = animFraction * (4f * PI.toFloat())

        if (state == State.ONE_TIME_100) {
            val (topUpProgress, checkProgress) = computeOneTimeValues()

            if (topUpProgress > 0f) {
                val animatedTop = splitY - (splitY - batteryBounds.top) * topUpProgress
                if (topUpProgress >= 0.995f) {
                    canvas.drawRect(
                        batteryBounds.left,
                        batteryBounds.top,
                        batteryBounds.right,
                        splitY + waveAmplitude * 2f,
                        fillTopUpPaint
                    )
                } else {
                    buildHorizontalWaveFillPath(
                        topY = animatedTop,
                        bottomY = splitY + waveAmplitude * 2f,
                        amplitude = waveAmplitude,
                        phase = wavePhase + PI.toFloat() * 0.5f
                    )
                    canvas.drawPath(wavePath, fillTopUpPaint)
                }
            }

            // Main 80% block with wavy top edge above the green top-off start
            buildHorizontalWaveFillPath(
                topY = splitY,
                bottomY = batteryBounds.bottom,
                amplitude = waveAmplitude,
                phase = wavePhase
            )
            canvas.drawPath(wavePath, fill80Paint)

            if (checkProgress > 0f) {
                drawCheckmark(canvas, checkProgress)
            }
        } else if (state == State.LIMIT_80) {
            buildHorizontalWaveFillPath(
                topY = splitY,
                bottomY = batteryBounds.bottom,
                amplitude = waveAmplitude,
                phase = wavePhase
            )
            canvas.drawPath(wavePath, fill80Paint)
        }

        canvas.restore()
    }

    private fun computeOneTimeValues(): Pair<Float, Float> {
        val t = animFraction
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return 1f to 1f
        }
        val topUp = when {
            t < 0.52f -> easeInOut(t / 0.52f)
            t < 0.90f -> 1f
            else -> 1f - (t - 0.90f) / 0.10f
        }
        val check = when {
            t in 0.54f..0.64f -> easeInOut((t - 0.54f) / 0.10f)
            t in 0.64f..0.88f -> 1f
            else -> 0f
        }
        return topUp to check
    }

    private fun buildHorizontalWaveFillPath(
        topY: Float,
        bottomY: Float,
        amplitude: Float,
        phase: Float
    ) {
        wavePath.reset()
        val left = batteryBounds.left
        val right = batteryBounds.right
        val width = batteryBounds.width()
        val cycles = 1.6f
        val steps = 24

        wavePath.moveTo(left, bottomY)
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val x = left + width * frac
            val waveOffset = amplitude * sin(frac * cycles * 2f * PI.toFloat() + phase)
            wavePath.lineTo(x, topY + waveOffset)
        }
        wavePath.lineTo(right, bottomY)
        wavePath.close()
    }

    private fun drawCheckmark(canvas: Canvas, progress: Float) {
        val centerX = batteryBounds.centerX()
        val centerY = (splitY + batteryBounds.bottom) / 2f
        val size = batteryBounds.width() * 0.34f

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

    private fun updateAnimationState() {
        val shouldAnimate = (state == State.LIMIT_80 || state == State.ONE_TIME_100) && isAttachedToWindow
        if (shouldAnimate) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                if (!animator.isStarted) {
                    animator.start()
                }
            } else {
                invalidate()
            }
        } else {
            animator.cancel()
            animFraction = 0f
        }
    }

    companion object {
        private const val DESIGN_WIDTH = 32f
        private const val DESIGN_HEIGHT = 56f
        private const val SPLIT_Y_RATIO = 20f / 56f
    }
}
