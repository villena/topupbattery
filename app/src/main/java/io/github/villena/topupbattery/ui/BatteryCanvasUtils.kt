// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.graphics.Path

internal object BatteryCanvasUtils {

    fun easeInOut(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    fun populateCheckmarkPath(
        path: Path,
        centerX: Float,
        centerY: Float,
        size: Float,
        progress: Float
    ) {
        val startX = centerX - size * 0.55f
        val startY = centerY + size * 0.05f
        val midX = centerX - size * 0.12f
        val midY = centerY + size * 0.48f
        val endX = centerX + size * 0.65f
        val endY = centerY - size * 0.42f

        path.reset()
        path.moveTo(startX, startY)
        if (progress <= 0.4f) {
            val seg = progress / 0.4f
            path.lineTo(
                startX + (midX - startX) * seg,
                startY + (midY - startY) * seg
            )
        } else {
            val seg = (progress - 0.4f) / 0.6f
            path.lineTo(midX, midY)
            path.lineTo(
                midX + (endX - midX) * seg,
                midY + (endY - midY) * seg
            )
        }
    }
}
