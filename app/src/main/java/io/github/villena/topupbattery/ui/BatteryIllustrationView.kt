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
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat
import io.github.villena.topupbattery.R

/**
 * Ilustración vectorial de la batería estilo Ajustes de Pixel, reactiva al estado de carga:
 * - [State.DISABLED]: silueta completa en gris claro.
 * - [State.LIMIT_80]: 80 % inferior fijo en gris oscuro y 20 % superior en gris claro.
 * - [State.ONE_TIME_100]: 80 % inferior en gris oscuro y 20 % superior animándose en verde del 80 % al 100 %.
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
        color = ContextCompat.getColor(context, R.color.battery_empty_bg)
    }

    private val fill80Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.battery_fill_80)
    }

    private val fillTopUpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.battery_fill_topup)
    }

    private val batteryPath = Path()
    private val batteryBounds = RectF()
    private var splitY = 0f

    private var state: State = State.DISABLED
    private var topUpProgress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1.35f).apply {
        duration = 1900L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener { anim ->
            val raw = anim.animatedValue as Float
            topUpProgress = raw.coerceIn(0f, 1f)
            invalidate()
        }
    }

    fun setState(newState: State) {
        if (state == newState) return
        state = newState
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

        // Mismas proporciones que el icono de la app (32 x 56 en viewport 108 x 108)
        val scale = minOf(availW / DESIGN_WIDTH, availH / DESIGN_HEIGHT)
        val drawnW = DESIGN_WIDTH * scale
        val drawnH = DESIGN_HEIGHT * scale

        val left = paddingLeft + (availW - drawnW) / 2f
        val top = paddingTop + (availH - drawnH) / 2f
        val right = left + drawnW
        val bottom = top + drawnH

        batteryBounds.set(left, top, right, bottom)
        splitY = top + SPLIT_Y_RATIO * drawnH

        // Borne superior (x: 8..24, y: 0..6, esquinas superiores redondeadas)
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

        // Cuerpo principal (x: 0..32, y: 5..56, radio 6)
        val bodyRect = RectF(
            left,
            top + 5f * scale,
            right,
            bottom
        )
        val bodyRadius = 6f * scale
        batteryPath.addRoundRect(bodyRect, bodyRadius, bodyRadius, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (batteryBounds.isEmpty) return

        canvas.save()
        canvas.clipPath(batteryPath)

        // Base vacía / desactivada
        canvas.drawRect(batteryBounds, emptyPaint)

        if (state == State.LIMIT_80 || state == State.ONE_TIME_100) {
            // 80 % inferior en gris oscuro
            canvas.drawRect(
                batteryBounds.left,
                splitY,
                batteryBounds.right,
                batteryBounds.bottom,
                fill80Paint
            )
        }

        if (state == State.ONE_TIME_100 && topUpProgress > 0f) {
            // 20 % superior + borne animándose en verde de abajo hacia arriba
            val animatedTop = splitY - (splitY - batteryBounds.top) * topUpProgress
            canvas.drawRect(
                batteryBounds.left,
                animatedTop,
                batteryBounds.right,
                splitY,
                fillTopUpPaint
            )
        }

        canvas.restore()
    }

    private fun updateAnimationState() {
        if (state == State.ONE_TIME_100 && isAttachedToWindow) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                if (!animator.isStarted) {
                    animator.start()
                }
            } else {
                topUpProgress = 1f
            }
        } else {
            animator.cancel()
            topUpProgress = 0f
        }
    }

    companion object {
        private const val DESIGN_WIDTH = 32f
        private const val DESIGN_HEIGHT = 56f
        private const val SPLIT_Y_RATIO = 18f / 56f
    }
}
