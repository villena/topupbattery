// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 Victor Villena

package io.github.villena.topupbattery.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ClickableSpan
import android.text.style.ReplacementSpan
import android.text.style.TypefaceSpan
import android.view.View
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.color.MaterialColors
import io.github.villena.topupbattery.R
import kotlin.math.ceil

fun SpannableStringBuilder.appendInlineLink(
    label: String,
    linkColor: Int,
    onClick: () -> Unit
) {
    val start = length
    append(label)
    setSpan(
        object : ClickableSpan() {
            override fun onClick(widget: View) = onClick()
            override fun updateDrawState(ds: TextPaint) {
                ds.color = linkColor
                ds.isUnderlineText = false
            }
        },
        start,
        length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
    )
}

fun TextView.setTextWithInlineCode(text: String, token: String) {
    val start = text.indexOf(token)
    if (start < 0) {
        this.text = text
        return
    }

    val bgColor = MaterialColors.getColor(
        this,
        com.google.android.material.R.attr.colorSurfaceContainerHighest
    )
    val fgColor = MaterialColors.getColor(
        this,
        com.google.android.material.R.attr.colorOnSurface
    )
    val codeTypeface = ResourcesCompat.getFont(context, R.font.google_sans_code)
        ?: Typeface.MONOSPACE
    val density = resources.displayMetrics.density

    val spannable = SpannableStringBuilder(text)
    spannable.setSpan(
        InlineCodeSpan(
            bgColor = bgColor,
            fgColor = fgColor,
            codeTypeface = codeTypeface,
            horizontalPaddingPx = 5f * density,
            verticalPaddingPx = 1.5f * density,
            cornerRadiusPx = 6f * density
        ),
        start,
        start + token.length,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
    )
    this.text = spannable
}

fun TextView.setTextWithBoldToken(text: String, token: String) {
    val start = text.indexOf(token)
    if (start < 0) {
        this.text = text
        return
    }
    val boldTypeface = Typeface.create(typeface, 700, false)
    this.text = SpannableStringBuilder(text).apply {
        setSpan(
            TypefaceSpan(boldTypeface),
            start,
            start + token.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
}

private class InlineCodeSpan(
    bgColor: Int,
    private val fgColor: Int,
    private val codeTypeface: Typeface,
    private val horizontalPaddingPx: Float,
    private val verticalPaddingPx: Float,
    private val cornerRadiusPx: Float
) : ReplacementSpan() {

    private val codePaint = Paint()
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bgColor
    }
    private val bgRect = RectF()

    private fun configureCodePaint(source: Paint) {
        codePaint.set(source)
        codePaint.typeface = codeTypeface
        codePaint.textSize = source.textSize * 0.84f
    }

    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?
    ): Int {
        configureCodePaint(paint)
        return ceil(
            codePaint.measureText(text, start, end) + horizontalPaddingPx * 2f
        ).toInt()
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint
    ) {
        configureCodePaint(paint)
        val fm = codePaint.fontMetrics
        val textWidth = codePaint.measureText(text, start, end)
        bgRect.set(
            x,
            y + fm.ascent - verticalPaddingPx,
            x + textWidth + horizontalPaddingPx * 2f,
            y + fm.descent + verticalPaddingPx
        )
        canvas.drawRoundRect(bgRect, cornerRadiusPx, cornerRadiusPx, bgPaint)

        codePaint.color = fgColor
        canvas.drawText(text, start, end, x + horizontalPaddingPx, y.toFloat(), codePaint)
    }
}
