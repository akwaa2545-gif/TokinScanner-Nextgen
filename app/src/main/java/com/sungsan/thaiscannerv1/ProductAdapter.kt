package com.sungsan.thaiscannerv1

import android.animation.ObjectAnimator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnNextLayout
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

internal fun newBoxIndex(rows: List<ProductList>, previous: Set<Pair<String, String>>): Int =
    rows.indexOfFirst { !it.isDivider && (it.LotNo to it.PkgID) !in previous }

class ProductAdapter(var productList: ArrayList<ProductList>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private data class DisplayedBoxes(val keys: Set<Pair<String, String>>)

    private var latest = RecyclerView.NO_POSITION
    private var highlighted = false

    companion object {
        const val VIEW_TYPE_NORMAL = 0
        const val VIEW_TYPE_DIVIDER = 1
    }

    class LotViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tv_PartNo: TextView = itemView.findViewById(R.id.product_partno)
        val tv_LotNo: TextView = itemView.findViewById(R.id.product_lotno)
        val tv_Qty: TextView = itemView.findViewById(R.id.product_qty)
        val tv_BoxID: TextView = itemView.findViewById(R.id.product_boxid)
        private val cells = itemView.findViewById<View>(R.id.product_lot_cells)
        private val values = listOf(tv_PartNo, tv_LotNo, tv_Qty, tv_BoxID)
        private var pulse: ObjectAnimator? = null

        fun present(position: Int, latest: Boolean, flash: Boolean) {
            cancelPulse()
            val fill = when {
                latest -> R.color.count_recent
                position % 2 == 1 -> R.color.count_alternate
                else -> R.color.ui_paper
            }
            val background = ContextCompat.getColor(itemView.context, fill)
            val ink = if (latest) R.color.count_recent_ink else R.color.lot_ink
            values.forEach { it.setTextColor(ContextCompat.getColor(itemView.context, ink)) }
            cells.setBackgroundColor(background)
            cells.foreground = if (latest) ContextCompat.getDrawable(itemView.context, R.drawable.count_recent_edge) else null
            if (flash && startupMotionEnabled(itemView.context)) {
                val start = ContextCompat.getColor(itemView.context, R.color.count_pulse)
                pulse = ObjectAnimator.ofArgb(cells, "backgroundColor", start, background).apply {
                    duration = 520L
                    start()
                }
            }
        }

        fun cancelPulse() {
            pulse?.cancel()
            pulse = null
        }
    }

    class DividerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        // A new adapter is attached after each accepted scan. Compare identities, not sort order.
        val previous = recyclerView.getTag(R.id.count_displayed_boxes) as? DisplayedBoxes
        val keys = productList.mapTo(mutableSetOf()) { it.LotNo to it.PkgID }
        recyclerView.setTag(R.id.count_displayed_boxes, DisplayedBoxes(keys))
        latest = newBoxIndex(productList, previous?.keys.orEmpty())
        if (latest >= 0) recyclerView.doOnNextLayout {
            if (recyclerView.adapter === this && latest < itemCount && recyclerView.canScrollVertically(1)) {
                recyclerView.scrollToPosition(latest)
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        return if (productList[position].isDivider) VIEW_TYPE_DIVIDER else VIEW_TYPE_NORMAL
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_DIVIDER) {
            val itemView = LayoutInflater.from(parent.context).inflate(R.layout.product_lot_divider, parent, false)
            DividerViewHolder(itemView)
        } else {
            val itemView = LayoutInflater.from(parent.context).inflate(R.layout.product_lot_list, parent, false)
            LotViewHolder(itemView)
        }
    }

    override fun getItemCount(): Int = productList.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is LotViewHolder) {
            val currentItem = productList[position]
            holder.tv_PartNo.text = currentItem.PartNo
            holder.tv_LotNo.text = currentItem.LotNo
            holder.tv_Qty.text = "%,d".format(Locale.US, currentItem.Qty.toInt())
            holder.tv_BoxID.text = currentItem.PkgID
            val recent = position == latest
            holder.present(position, recent, recent && !highlighted)
            if (recent) highlighted = true
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder is LotViewHolder) holder.cancelPulse()
        super.onViewRecycled(holder)
    }
}
