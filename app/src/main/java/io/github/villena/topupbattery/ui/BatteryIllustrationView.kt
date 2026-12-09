// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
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
import androidx.core.graphics.withClip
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
    private val terminalRect = RectF()
    private val bodyRect = RectF()
    private val terminalRadii = FloatArray(8)
    private var splitY = 0f

    private var state: State = State.DISABLED
    private var adaptiveTopUp: Boolean = false
    private var animFraction = 0f
    private var wavePhase = 0f
    private var currentBaseProgress = 0f
    private var currentTopUpProgress = 0f
    private var currentCheckProgress = 0f

    private var transitionAnimator: ValueAnimator? = null
    private var isTransitioningTo80 = false
    private var transitionBase = 1f
    private var transitionTopUp = 0f
    private var transitionCheck = 0f

    private val waveAnimator = ValueAnimator.ofFloat(0f, 2f * PI.toFloat()).apply {
        duration = 1600L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            wavePhase = anim.animatedValue as Float
            invalidate()
        }
    }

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

    fun setAdaptiveTopUp(adaptive: Boolean) {
        if (adaptiveTopUp == adaptive) return
        adaptiveTopUp = adaptive
        if (state == State.ONE_TIME_100) {
            animator.cancel()
            animFraction = 0f
            updateAnimationState()
            invalidate()
        }
    }

    fun setState(newState: State) {
        if (state == newState) return
        val previousState = state

        val fromBase: Float
        val fromTopUp: Float
        val fromCheck: Float
        when {
            isTransitioningTo80 -> {
                fromBase = transitionBase
                fromTopUp = transitionTopUp
                fromCheck = transitionCheck
            }
            previousState == State.ONE_TIME_100 -> {
                computeOneTimeValues()
                fromBase = currentBaseProgress
                fromTopUp = currentTopUpProgress
                fromCheck = currentCheckProgress
            }
            previousState == State.LIMIT_80 -> {
                fromBase = 1f
                fromTopUp = 0f
                fromCheck = 0f
            }
            else -> {
                fromBase = 0f
                fromTopUp = 0f
                fromCheck = 0f
            }
        }

        cancelTransitionTo80()
        state = newState

        if (newState == State.ONE_TIME_100) {
            val totalMs = oneTimeTotalDurationMs()
            val pauseOffset = if (adaptiveTopUp) PAUSE_AT_80_MS else 0f
            val startFraction = when {
                previousState == State.LIMIT_80 && fromBase >= 0.995f ->
                    (FILL_BASE_MS + pauseOffset) / totalMs
                previousState == State.LIMIT_80 ->
                    (fromBase.coerceIn(0f, 1f) * FILL_BASE_MS) / totalMs
                else -> 0f
            }
            animator.cancel()
            animFraction = startFraction
            updateAnimationState(startFraction)
        } else if (newState == State.LIMIT_80 && previousState == State.ONE_TIME_100 &&
            ValueAnimator.areAnimatorsEnabled()
        ) {
            startTransitionTo80(fromBase, fromTopUp, fromCheck)
            updateAnimationState()
        } else {
            updateAnimationState()
        }
        invalidate()
    }

    private fun cancelTransitionTo80() {
        transitionAnimator?.cancel()
        transitionAnimator = null
        isTransitioningTo80 = false
    }

    private fun startTransitionTo80(fromBase: Float, fromTopUp: Float, fromCheck: Float) {
        val startBase = fromBase.coerceIn(0f, 1f)
        val startTopUp = fromTopUp.coerceIn(0f, 1f)
        val startCheck = fromCheck.coerceIn(0f, 1f)

        if (startTopUp <= 0.005f && startBase >= 0.995f) {
            return
        }

        isTransitioningTo80 = true
        transitionBase = if (startTopUp > 0.005f) 1f else startBase
        transitionTopUp = startTopUp
        transitionCheck = startCheck

        val durationMs = if (startTopUp > 0.005f) {
            (startTopUp * 260f).toLong().coerceIn(140L, 280L)
        } else {
            ((1f - startBase) * 450f).toLong().coerceIn(140L, 450L)
        }

        transitionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                val p = easeInOut(anim.animatedValue as Float)
                if (startTopUp > 0.005f) {
                    transitionBase = 1f
                    transitionTopUp = startTopUp * (1f - p)
                    transitionCheck = (startCheck * (1f - p * 3f)).coerceIn(0f, 1f)
                } else {
                    transitionBase = startBase + (1f - startBase) * p
                    transitionTopUp = 0f
                    transitionCheck = 0f
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (transitionAnimator === animation) {
                        isTransitioningTo80 = false
                        transitionAnimator = null
                        invalidate()
                    }
                }
            })
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimationState()
    }

    override fun onDetachedFromWindow() {
        cancelTransitionTo80()
        waveAnimator.cancel()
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
        terminalRect.set(
            left + 8f * scale,
            top,
            left + 24f * scale,
            top + 6f * scale
        )
        val terminalRadius = 2f * scale
        terminalRadii[0] = terminalRadius
        terminalRadii[1] = terminalRadius
        terminalRadii[2] = terminalRadius
        terminalRadii[3] = terminalRadius
        batteryPath.addRoundRect(terminalRect, terminalRadii, Path.Direction.CW)

        // Main body (x: 0..32, y: 5..56, radius 6)
        bodyRect.set(left, top + 5f * scale, right, bottom)
        val bodyRadius = 6f * scale
        batteryPath.addRoundRect(bodyRect, bodyRadius, bodyRadius, Path.Direction.CW)

        checkPaint.strokeWidth = drawnW * 0.11f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (batteryBounds.isEmpty) return

        canvas.withClip(batteryPath) {
            // Empty / disabled base
            drawRect(batteryBounds, emptyPaint)

        val waveAmplitude = (batteryBounds.width() * 0.05f).coerceAtLeast(2.5f)
        val maxGap = (batteryBounds.height() * 0.065f).coerceAtLeast(waveAmplitude * 1.6f)

        if (state == State.ONE_TIME_100 || isTransitioningTo80) {
            val baseProgress: Float
            val topUpProgress: Float
            val checkProgress: Float
            if (isTransitioningTo80) {
                baseProgress = transitionBase
                topUpProgress = transitionTopUp
                checkProgress = transitionCheck
            } else {
                computeOneTimeValues()
                baseProgress = currentBaseProgress
                topUpProgress = currentTopUpProgress
                checkProgress = currentCheckProgress
            }

            val baseTargetTop = splitY + maxGap

            if (topUpProgress > 0f) {
                val isFull = topUpProgress >= 0.995f
                val animatedTop = splitY - (splitY - batteryBounds.top) * topUpProgress
                buildTopUpWaveBandPath(
                    topY = if (isFull) batteryBounds.top else animatedTop,
                    bottomY = splitY,
                    topAmplitude = waveAmplitude,
                    bottomAmplitude = waveAmplitude,
                    topPhase = wavePhase,
                    bottomPhase = wavePhase,
                    flatTop = isFull
                )
                canvas.drawPath(wavePath, fillTopUpPaint)
            }

            if (baseProgress > 0f) {
                val baseTop = batteryBounds.bottom - (batteryBounds.bottom - baseTargetTop) * baseProgress
                buildHorizontalWaveFillPath(
                    topY = baseTop,
                    bottomY = batteryBounds.bottom,
                    amplitude = waveAmplitude,
                    phase = wavePhase
                )
                canvas.drawPath(wavePath, fill80Paint)
            }

            if (checkProgress > 0f) {
                drawCheckmark(canvas, checkProgress)
            }
        } else if (state == State.LIMIT_80) {
            buildHorizontalWaveFillPath(
                topY = splitY + maxGap,
                bottomY = batteryBounds.bottom,
                amplitude = waveAmplitude,
                phase = wavePhase
            )
            canvas.drawPath(wavePath, fill80Paint)
        }
        }
    }

    private fun computeOneTimeValues() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            currentBaseProgress = 1f
            currentTopUpProgress = 1f
            currentCheckProgress = 1f
            return
        }
        val fillBaseMs = FILL_BASE_MS
        val pauseAt80Ms = if (adaptiveTopUp) PAUSE_AT_80_MS else 0f
        val fillTopUpMs = FILL_TOP_UP_MS
        val holdFullMs = HOLD_FULL_MS
        val drainTopUpMs = DRAIN_TOP_UP_MS
        val drainBaseMs = DRAIN_BASE_MS
        val totalMs = fillBaseMs + pauseAt80Ms + fillTopUpMs + holdFullMs + drainTopUpMs + drainBaseMs

        val elapsed = animFraction * totalMs

        val tTopUpStart = fillBaseMs + pauseAt80Ms
        val tFullStart = tTopUpStart + fillTopUpMs
        val tDrainTopUpStart = tFullStart + holdFullMs
        val tDrainBaseStart = tDrainTopUpStart + drainTopUpMs

        currentBaseProgress = when {
            elapsed < fillBaseMs -> (elapsed / fillBaseMs).coerceIn(0f, 1f)
            elapsed < tDrainBaseStart -> 1f
            else -> (1f - (elapsed - tDrainBaseStart) / drainBaseMs).coerceIn(0f, 1f)
        }

        currentTopUpProgress = when {
            elapsed < tTopUpStart -> 0f
            elapsed < tFullStart -> easeInOut((elapsed - tTopUpStart) / fillTopUpMs)
            elapsed < tDrainTopUpStart -> 1f
            elapsed < tDrainBaseStart -> (1f - (elapsed - tDrainTopUpStart) / drainTopUpMs).coerceIn(0f, 1f)
            else -> 0f
        }

        val checkDrawEnd = tFullStart + CHECK_DRAW_MS
        currentCheckProgress = when {
            elapsed in tFullStart..checkDrawEnd -> easeInOut((elapsed - tFullStart) / CHECK_DRAW_MS)
            elapsed in checkDrawEnd..tDrainTopUpStart -> 1f
            else -> 0f
        }
    }

    private fun buildHorizontalWaveFillPath(
        topY: Float,
        bottomY: Float,
        amplitude: Float,
        phase: Float
    ) {
        wavePath.reset()
        val width = batteryBounds.width()
        val normPhase = ((phase / (2f * PI.toFloat())) % 1f + 1f) % 1f
        val startX = batteryBounds.left - normPhase * width

        wavePath.moveTo(startX, bottomY)
        wavePath.lineTo(startX, topY)
        for (rep in 0..1) {
            val x0 = startX + rep * width
            wavePath.cubicTo(
                x0 + width * 0.125f, topY - amplitude,
                x0 + width * 0.375f, topY - amplitude,
                x0 + width * 0.5f, topY
            )
            wavePath.cubicTo(
                x0 + width * 0.625f, topY + amplitude,
                x0 + width * 0.875f, topY + amplitude,
                x0 + width, topY
            )
        }
        wavePath.lineTo(startX + 2f * width, bottomY)
        wavePath.close()
    }

    private fun buildTopUpWaveBandPath(
        topY: Float,
        bottomY: Float,
        topAmplitude: Float,
        bottomAmplitude: Float,
        topPhase: Float,
        bottomPhase: Float,
        flatTop: Boolean
    ) {
        wavePath.reset()
        val width = batteryBounds.width()
        val normTop = ((topPhase / (2f * PI.toFloat())) % 1f + 1f) % 1f
        val startXTop = batteryBounds.left - normTop * width
        val normBottom = ((bottomPhase / (2f * PI.toFloat())) % 1f + 1f) % 1f
        val startXBottom = batteryBounds.left - normBottom * width

        if (flatTop) {
            wavePath.moveTo(batteryBounds.left, topY)
            wavePath.lineTo(startXBottom + 2f * width, topY)
        } else {
            wavePath.moveTo(startXTop, topY)
            for (rep in 0..1) {
                val x0 = startXTop + rep * width
                wavePath.cubicTo(
                    x0 + width * 0.125f, topY - topAmplitude,
                    x0 + width * 0.375f, topY - topAmplitude,
                    x0 + width * 0.5f, topY
                )
                wavePath.cubicTo(
                    x0 + width * 0.625f, topY + topAmplitude,
                    x0 + width * 0.875f, topY + topAmplitude,
                    x0 + width, topY
                )
            }
            wavePath.lineTo(startXBottom + 2f * width, topY)
        }

        wavePath.lineTo(startXBottom + 2f * width, bottomY)
        for (rep in 1 downTo 0) {
            val x0 = startXBottom + rep * width
            wavePath.cubicTo(
                x0 + width * 0.875f, bottomY + bottomAmplitude,
                x0 + width * 0.625f, bottomY + bottomAmplitude,
                x0 + width * 0.5f, bottomY
            )
            wavePath.cubicTo(
                x0 + width * 0.375f, bottomY - bottomAmplitude,
                x0 + width * 0.125f, bottomY - bottomAmplitude,
                x0, bottomY
            )
        }
        wavePath.close()
    }

    private fun drawCheckmark(canvas: Canvas, progress: Float) {
        val centerX = batteryBounds.centerX()
        val centerY = (splitY + batteryBounds.bottom) / 2f
        val size = batteryBounds.width() * 0.34f

        BatteryCanvasUtils.populateCheckmarkPath(checkPath, centerX, centerY, size, progress)
        canvas.drawPath(checkPath, checkPaint)
    }

    private fun easeInOut(x: Float): Float = BatteryCanvasUtils.easeInOut(x)

    private fun oneTimeTotalDurationMs(): Float {
        val pause = if (adaptiveTopUp) PAUSE_AT_80_MS else 0f
        return FILL_BASE_MS + pause + FILL_TOP_UP_MS + HOLD_FULL_MS + DRAIN_TOP_UP_MS + DRAIN_BASE_MS
    }

    private fun updateAnimationState(startFraction: Float = 0f) {
        val isVisible = isAttachedToWindow && isShown && windowVisibility == VISIBLE
        val shouldAnimateWave = (state == State.LIMIT_80 || state == State.ONE_TIME_100) && isVisible
        val shouldAnimateLevel = state == State.ONE_TIME_100 && isVisible

        if (shouldAnimateWave) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                if (!waveAnimator.isStarted) {
                    waveAnimator.start()
                }
            } else {
                invalidate()
            }
        } else {
            waveAnimator.cancel()
            wavePhase = 0f
        }

        if (shouldAnimateLevel) {
            animator.duration = oneTimeTotalDurationMs().toLong()
            if (ValueAnimator.areAnimatorsEnabled()) {
                if (!animator.isStarted) {
                    animator.start()
                    if (startFraction > 0f) {
                        animator.setCurrentFraction(startFraction)
                    }
                }
            } else {
                invalidate()
            }
        } else {
            if (state != State.LIMIT_80) {
                cancelTransitionTo80()
            }
            animator.cancel()
            animFraction = 0f
        }
    }

    companion object {
        private const val DESIGN_WIDTH = 32f
        private const val FILL_BASE_MS = 1100f
        private const val PAUSE_AT_80_MS = 600f
        private const val FILL_TOP_UP_MS = 450f
        private const val HOLD_FULL_MS = 850f
        private const val CHECK_DRAW_MS = 260f
        private const val DRAIN_TOP_UP_MS = 180f
        private const val DRAIN_BASE_MS = 340f
        private const val DESIGN_HEIGHT = 56f
        private const val SPLIT_Y_RATIO = 20f / 56f
    }
}
