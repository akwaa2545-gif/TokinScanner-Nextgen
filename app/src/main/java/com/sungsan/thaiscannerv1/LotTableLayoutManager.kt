package com.sungsan.thaiscannerv1

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.children
import androidx.recyclerview.widget.LinearLayoutManager
import kotlin.math.abs
import kotlin.math.roundToInt

/** Fits more rows while allowing long labels and larger fonts to grow. */
internal class LotTableLayoutManager(
    context: Context,
    private val counting: Boolean = false,
) : LinearLayoutManager(context) {
    private val metrics = context.resources.displayMetrics
    private val divider = dp(1)
    private val compactCellHeight = dp(12)
    private val compactCountHeight = dp(15)
    private val normalCellHeight = dp(19)
    private val normalCountHeight = dp(30)
    private val normalPadding = dp(4)

    override fun measureChildWithMargins(child: View, widthUsed: Int, heightUsed: Int) {
        val available = height - paddingTop - paddingBottom
        val rowBudget = if (available > 0 && itemCount > 0) available / itemCount else normalCountHeight + divider
        val row = child as? ViewGroup
        if (row != null) {
            if (counting) fitCountRow(row, rowBudget) else fitPickingRow(row, rowBudget)
        }
        super.measureChildWithMargins(child, widthUsed, heightUsed)
    }

    private fun fitPickingRow(row: ViewGroup, rowBudget: Int) {
        val minHeight = (rowBudget - divider).coerceIn(compactCellHeight, normalCellHeight)
        val compact = minHeight < normalCellHeight
        row.children.filterIsInstance<TextView>().forEach { cell ->
            if (cell.minHeight != minHeight) cell.minHeight = minHeight
            setTextSize(cell, if (compact) 11f else 12f)
            val start = if (compact) dp(2) else if (cell.id == R.id.pk_LotNo) dp(8) else normalPadding
            val end = if (compact) dp(2) else normalPadding
            if (cell.paddingStart != start || cell.paddingEnd != end) {
                cell.setPaddingRelative(start, cell.paddingTop, end, cell.paddingBottom)
            }
        }
    }

    private fun fitCountRow(row: ViewGroup, rowBudget: Int) {
        val padding = ((rowBudget - dp(18)) / 2).coerceIn(0, normalPadding)
        val dividerLabel = row.findViewById<TextView>(R.id.divider_label)
        if (dividerLabel != null) {
            setVerticalPadding(dividerLabel, padding)
            return
        }
        val cells = row.findViewById<ViewGroup>(R.id.product_lot_cells) ?: return
        val minHeight = (rowBudget - divider).coerceIn(compactCountHeight, normalCountHeight)
        if (cells.minimumHeight != minHeight) cells.minimumHeight = minHeight
        cells.children.filterIsInstance<TextView>().forEach {
            setVerticalPadding(it, padding)
            setTextSize(it, if (rowBudget < dp(23)) 11f else 13f)
        }
    }

    private fun setVerticalPadding(view: View, padding: Int) {
        if (view.paddingTop != padding || view.paddingBottom != padding) {
            view.setPaddingRelative(view.paddingStart, padding, view.paddingEnd, padding)
        }
    }

    private fun setTextSize(view: TextView, sp: Float) {
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
        if (abs(view.textSize - px) > 0.01f) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    }

    private fun dp(value: Int): Int = (value * metrics.density).roundToInt()
}
