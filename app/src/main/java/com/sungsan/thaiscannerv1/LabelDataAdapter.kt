package com.sungsan.thaiscannerv1

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import java.util.Locale

class LabelDataAdapter(var confirmData:ArrayList<LabelData>):RecyclerView.Adapter<LabelDataAdapter.DataViewHolder>() {
    class DataViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tv_mfg_partno: TextView = itemView.findViewById(R.id.tv_mfg_partno)
        val tv_mfg_lotno: TextView = itemView.findViewById(R.id.tv_mfg_lotno)
        val tv_endusr_partno: TextView = itemView.findViewById(R.id.tv_endusr_partno)
        val tv_endusr_lotno: TextView = itemView.findViewById(R.id.tv_endusr_lotno)
        val tv_label_qty: TextView = itemView.findViewById(R.id.tv_label_qty)
        val tv_confirm_result: TextView = itemView.findViewById(R.id.tv_confirm_result)
        val resultDot: View = itemView.findViewById(R.id.count_plp_result_dot)

    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DataViewHolder {
        val itemView =
            LayoutInflater.from(parent.context).inflate(R.layout.confirm_kemet_label, parent, false)
        return DataViewHolder(itemView)
    }

    override fun getItemCount(): Int {
        return confirmData.size
    }

    override fun onBindViewHolder(holder: DataViewHolder, position: Int) {
        val currentItem = confirmData[position]
        holder.tv_mfg_partno.text = currentItem.MfgPartNo
        holder.tv_mfg_lotno.text = currentItem.MfgLotNo
        holder.tv_endusr_partno.text = currentItem.CustPartNo
        holder.tv_endusr_lotno.text = currentItem.CustLotNo
        holder.tv_label_qty.text = "%,d".format(Locale.US,currentItem.Qty)
        holder.tv_confirm_result.text = currentItem.Result

        val pending = currentItem.Result.isBlank()
        val color = when {
            currentItem.Result == "OK" -> R.color.ui_ready
            pending -> R.color.ui_warning
            else -> R.color.ui_error
        }
        val context = holder.itemView.context
        val resultColor = ContextCompat.getColor(context, color)
        holder.tv_confirm_result.isVisible = !pending
        holder.tv_confirm_result.setTextColor(resultColor)
        (holder.resultDot.background.mutate() as GradientDrawable).setColor(resultColor)
        holder.resultDot.importantForAccessibility = if (pending) {
            View.IMPORTANT_FOR_ACCESSIBILITY_YES
        } else {
            View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        holder.resultDot.contentDescription = if (pending) {
            context.getString(R.string.count_plp_waiting_label)
        } else {
            null
        }
    }

}