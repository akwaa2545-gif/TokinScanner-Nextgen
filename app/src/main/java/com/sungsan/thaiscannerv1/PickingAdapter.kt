package com.sungsan.thaiscannerv1

import android.animation.ValueAnimator
import android.graphics.drawable.LayerDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class PickingAdapter(var pickingList: ArrayList<PickingList>) :
    RecyclerView.Adapter<PickingAdapter.PickViewHolder>() {

    private var pulseShown = false
    private var latestPosition = RecyclerView.NO_POSITION

    class PickViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val pk_SeqNo: TextView = itemView.findViewById(R.id.pk_SeqNo)
        val pk_LotNo: TextView = itemView.findViewById(R.id.pk_LotNo)
        val pk_ReqQty: TextView = itemView.findViewById(R.id.pk_ReqQty)
        val pk_PickQty: TextView = itemView.findViewById(R.id.pk_PickQty)
        val pk_RemainQty: TextView = itemView.findViewById(R.id.pk_RemainQty)

        private val values = listOf(pk_SeqNo, pk_LotNo, pk_ReqQty, pk_PickQty, pk_RemainQty)

        private var pulse: ValueAnimator? = null

        fun stopPulse() {
            pulse?.cancel()
            pulse = null
        }

        fun pulse(fill: android.graphics.drawable.Drawable, restingColor: Int) {
            val startColor = ContextCompat.getColor(itemView.context, R.color.lot_pulse)
            pulse = ValueAnimator.ofArgb(startColor, restingColor).apply {
                duration = 520L
                addUpdateListener { fill.setTint(it.animatedValue as Int) }
                start()
            }
        }

        fun setValueColor(color: Int) {
            values.forEach { it.setTextColor(color) }
        }
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        val screen = recyclerView.rootView
        val request = screen.findViewById<TextView>(R.id.tv_pk_no)?.text?.toString().orEmpty()
        val carton = screen.findViewById<TextView>(R.id.tv_CartonNo)
            ?: screen.findViewById<TextView>(R.id.tv_carton_no)
        val job = Job(
            request,
            carton?.text?.toString().orEmpty(),
            screen.findViewById<TextView>(R.id.tv_part_no)?.text?.toString().orEmpty()
        )
        val quantities = pickingList.associate { it.key() to it.PickQty }
        val previous = recyclerView.getTag(R.id.pick_pack_previous_lots) as? LotSnapshot
        recyclerView.setTag(R.id.pick_pack_previous_lots, LotSnapshot(job, quantities))
        latestPosition = RecyclerView.NO_POSITION

        if (previous == null || request.isBlank() || previous.job != job ||
            previous.quantities.keys != quantities.keys
        ) return

        val changed = pickingList.indexOfFirst { it.PickQty > previous.quantities.getValue(it.key()) }
        if (changed >= 0) {
            latestPosition = changed
            recyclerView.post {
                if (recyclerView.adapter === this && changed < itemCount) {
                    recyclerView.scrollToPosition(changed)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PickViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.packing_list, parent, false)
        return PickViewHolder(itemView)
    }

    override fun getItemCount(): Int = pickingList.size

    override fun onBindViewHolder(holder: PickViewHolder, position: Int) {
        val lot = pickingList[position]
        holder.pk_SeqNo.text = lot.SeqNo.toString()
        holder.pk_LotNo.text = lot.LotNo
        holder.pk_ReqQty.text = quantity(lot.ReqQty)
        holder.pk_PickQty.text = quantity(lot.PickQty)
        holder.pk_RemainQty.text = quantity(lot.RemainQty)

        val completed = lot.RemainQty == 0
        val label = when {
            completed -> R.string.pick_pack_lot_done
            lot.PickQty > 0 -> R.string.pick_pack_lot_partial
            else -> R.string.pick_pack_lot_pending
        }
        val context = holder.itemView.context
        holder.pk_LotNo.contentDescription = lot.LotNo + ", " + context.getString(label)
        val valueTint = if (completed) R.color.lot_complete else R.color.lot_open
        holder.setValueColor(ContextCompat.getColor(context, valueTint))
        val rowBackground = if (position == latestPosition) {
            R.drawable.pick_pack_last_lot_row
        } else {
            R.drawable.pick_pack_lot_row
        }
        val rowFill = if (completed) R.color.pick_pack_lot_complete_fill else R.color.pick_pack_lot_open_fill
        holder.stopPulse()
        holder.itemView.setBackgroundResource(rowBackground)
        val background = holder.itemView.background.mutate() as LayerDrawable
        val fill = background.findDrawableByLayerId(R.id.pick_pack_lot_fill)
        val color = ContextCompat.getColor(context, rowFill)
        fill.setTint(color)
        if (position == latestPosition && !pulseShown && startupMotionEnabled(context)) {
            pulseShown = true
            holder.pulse(fill, color)
        }
    }

    override fun onViewRecycled(holder: PickViewHolder) {
        holder.stopPulse()
        super.onViewRecycled(holder)
    }

    private fun quantity(value: Int): String = "%,d".format(Locale.US, value)

    private fun PickingList.key(): Pair<Int, String> = SeqNo to LotNo

    private data class Job(val request: String, val carton: String, val part: String)

    private data class LotSnapshot(val job: Job, val quantities: Map<Pair<Int, String>, Int>)
}
