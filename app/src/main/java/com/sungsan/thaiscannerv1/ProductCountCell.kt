package com.sungsan.thaiscannerv1

import android.content.Context
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatTextView

/** Use the actual weighted column width. Keep the complete value if it must wrap. */
class ProductCountCell(context: Context, attrs: AttributeSet) : AppCompatTextView(context, attrs) {
    private val probe = Paint()
    internal var rowSizeSp = 13
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(widthMeasureSpec) - compoundPaddingLeft - compoundPaddingRight
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY && available > 0) {
            fitText(available)
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun fitText(available: Int) {
        probe.set(paint)
        probe.textScaleX = 1f
        val value = text.toString()
        var width = 0f
        for (sp in rowSizeSp downTo 11) {
            probe.textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), resources.displayMetrics,
            )
            width = probe.measureText(value)
            if (width <= available) break
        }
        if (textSize != probe.textSize) setTextSize(TypedValue.COMPLEX_UNIT_PX, probe.textSize)
        // Allow modest compression for wide identifiers, then prefer wrapping to truncation.
        val scale = if (width <= available) 1f else ((available - 1) / width).coerceAtLeast(0.85f)
        if (textScaleX != scale) textScaleX = scale
    }
}
