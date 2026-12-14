package com.sungsan.thaiscannerv1

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import kotlin.math.roundToInt

/** Reclaims vertical space on short displays before the lot table has to scroll. */
internal class LotRequestLayout(private val root: View) {
    private var compact: Boolean? = null

    fun fit(count: Int) {
        val dense = count >= 8 && root.resources.configuration.screenHeightDp < 560
        if (compact == dense) return
        compact = dense
        val bar = root.findViewById<View>(R.id.workflow_header)
        bar.minimumHeight = dp(if (dense) 40 else 51)
        bar.updatePadding(top = 0, bottom = 0)
        root.findViewById<TextView>(R.id.tb_title).textSize = if (dense) 17f else 19f
        val scanPadding = dp(if (dense) 3 else 8)
        root.findViewById<View>(R.id.editText_layout).updatePadding(top = scanPadding, bottom = scanPadding)
        root.findViewById<EditText>(R.id.EditTextBarcode).apply {
            minimumHeight = dp(if (dense) 28 else 38)
            minHeight = minimumHeight
            textSize = if (dense) 14f else 15f
        }
        fitDetails(root.findViewById(R.id.request_layout), dense)
        fitDetails(root.findViewById(R.id.lot_part_strip), dense)
        val header = root.findViewById<ViewGroup>(R.id.header_layout)
        header.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = dp(if (dense) 3 else 6) }
        header.children.filterIsInstance<TextView>().forEach {
            it.minimumHeight = dp(if (dense) 27 else 33)
            it.minHeight = it.minimumHeight
            it.textSize = if (dense) 11f else 12f
        }
        val footerPadding = dp(if (dense) 1 else 6)
        root.findViewById<View>(R.id.packing_toolbar).updatePadding(top = footerPadding, bottom = footerPadding)
    }

    private fun fitDetails(strip: ViewGroup, dense: Boolean) {
        strip.children.filterIsInstance<ViewGroup>().forEach { card ->
            val horizontal = dp(if (dense) 4 else 6)
            card.setPadding(horizontal, dp(if (dense) 1 else 4), horizontal, dp(if (dense) 2 else 4))
            card.children.filterIsInstance<TextView>().forEach { text ->
                val value = when (text.id) {
                    R.id.tv_pk_no, R.id.tv_total_qty, R.id.tv_ttl_pickqty,
                    R.id.tv_part_no, R.id.tv_CartonNo, R.id.tv_carton_no -> true
                    else -> false
                }
                text.textSize = if (value) {
                    if (dense) 13f else 15f
                } else {
                    if (dense) 11f else 12f
                }
            }
        }
    }

    private fun dp(value: Int) = (value * root.resources.displayMetrics.density).roundToInt()
}
