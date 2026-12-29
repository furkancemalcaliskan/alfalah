package com.alfalah.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

internal enum class WidgetFont(val resource: Int) {
    Regular(R.font.google_sans_regular),
    Medium(R.font.google_sans_medium),
    Bold(R.font.google_sans_bold),
}

/** The launcher and System UI inflate RemoteViews in a restricted context that cannot load app fonts. */
internal class WidgetLabels(private val context: Context, language: String) {
    private val metrics = context.resources.displayMetrics
    private val rasterDensity = metrics.density.coerceAtMost(2f)
    private val locale = Locale.forLanguageTag(language)
    private val direction = if (language == "ar") TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR

    fun bind(
        views: RemoteViews,
        id: Int,
        value: String,
        color: Int,
        sizeSp: Float = 10f,
        font: WidgetFont = WidgetFont.Regular,
        maxWidthDp: Int = 230,
        description: String = value,
    ) {
        val widthLimit = (maxWidthDp * rasterDensity).roundToInt().coerceAtLeast(3)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = context.resources.getFont(font.resource)
            textLocale = locale
            fontFeatureSettings = "tnum"
            this.color = color
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, metrics) * rasterDensity / metrics.density
            val desiredWidth = Layout.getDesiredWidth(value, this)
            if (desiredWidth > widthLimit - 2) textSize *= (widthLimit - 2) / desiredWidth
        }
        val width = ceil(Layout.getDesiredWidth(value, paint)).toInt().coerceIn(1, widthLimit - 2)
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(direction)
            .setIncludePad(false)
            .setMaxLines(1)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        val bitmap = createBitmap(width + 2, layout.height.coerceAtLeast(1) + 2).apply {
            density = (rasterDensity * 160).roundToInt()
        }
        val canvas = Canvas(bitmap)
        canvas.translate(1f, 1f)
        layout.draw(canvas)
        views.setImageViewBitmap(id, bitmap)
        views.setContentDescription(id, description)
    }
}
