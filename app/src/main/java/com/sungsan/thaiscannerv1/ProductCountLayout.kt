package com.sungsan.thaiscannerv1

import android.os.Build
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import kotlin.math.roundToInt

internal enum class CountDensity {
    NORMAL, DENSE, FULL
}

internal fun countDensity(rows: Int, screenHeightDp: Int) = when {
    screenHeightDp >= 560 || rows < 8 -> CountDensity.NORMAL
    rows < 15 -> CountDensity.DENSE
    else -> CountDensity.FULL
}

/** Keep one total view in the header while the available row height changes. */
internal class ProductCountLayout(private val root: LinearLayout) {
    private val header = root.findViewById<LinearLayout>(R.id.workflow_header)
    private val title = header.findViewById<TextView>(R.id.tb_title)
    private val total = header.findViewById<LinearLayout>(R.id.totalQty_layout)
    private val label = total.findViewById<TextView>(R.id.count_total_label)
    private val quantity = total.findViewById<TextView>(R.id.Total_Scan_Qty)
    private val scanPanel = root.findViewById<View>(R.id.editText_layout)
    private val input = root.findViewById<EditText>(R.id.EditTextBarcode)
    private val columns = root.findViewById<LinearLayout>(R.id.header_layout)
    private val footer = root.findViewById<View>(R.id.my_toolbar1)
    private val emptyArt = root.findViewById<View>(R.id.count_empty)
    private var density: CountDensity? = null
    private var lastInsets: WindowInsetsCompat? = null

    init {
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            lastInsets = insets
            applyInsets(insets)
            insets
        }
    }

    private fun applyInsets(insets: WindowInsetsCompat) {
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        // Android 10 on BT-A500 keeps a 24px status inset even in immersive mode.
        val top = if (density == CountDensity.FULL && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            insets.getInsets(WindowInsetsCompat.Type.displayCutout()).top
        } else bars.top
        root.setPadding(bars.left, top, bars.right, bars.bottom)
    }

    fun fit(rows: Int) {
        emptyArt.isVisible = rows == 0
        val mode = countDensity(rows, root.resources.configuration.screenHeightDp)
        if (mode == density) return
        density = mode
        lastInsets?.let(::applyInsets)

        val compact = mode != CountDensity.NORMAL
        val full = mode == CountDensity.FULL
        val horizontal = dp(if (compact) 8 else 12)
        header.minimumHeight = dp(if (full) 34 else if (compact) 40 else 51)
        header.setPaddingRelative(horizontal, 0, horizontal, 0)
        title.textSize = if (compact) 17f else 19f
        total.orientation = if (compact) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        label.setPaddingRelative(0, 0, dp(if (compact) 5 else 0), 0)
        quantity.textSize = if (compact) 18f else 22f

        val scanPadding = dp(if (compact) 3 else 8)
        scanPanel.updatePadding(top = scanPadding, bottom = scanPadding)
        setHeight(input, if (compact) 29 else 38)
        val footerPadding = dp(if (compact) 1 else 6)
        footer.updatePadding(top = footerPadding, bottom = footerPadding)
        columns.children.filterIsInstance<TextView>().forEach { cell ->
            setHeight(cell, if (full) 19 else if (compact) 22 else 29)
            cell.textSize = if (compact) 12f else 13f
        }
    }

    private fun setHeight(view: TextView, minDp: Int) {
        view.minimumHeight = dp(minDp)
        view.minHeight = view.minimumHeight
    }

    private fun dp(value: Int) = (value * root.resources.displayMetrics.density).roundToInt()
}
