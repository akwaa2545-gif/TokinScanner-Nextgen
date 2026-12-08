package com.sungsan.thaiscannerv1

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.sungsan.thaiscannerv1.PickingAdapter.PickViewHolder
import java.util.Locale

class LabelDataAdapter(var confirmData:ArrayList<LabelData>):RecyclerView.Adapter<LabelDataAdapter.DataViewHolder>() {
    class DataViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tv_mfg_partno: TextView = itemView.findViewById(R.id.tv_mfg_partno)
        val tv_mfg_lotno: TextView = itemView.findViewById(R.id.tv_mfg_lotno)
        val tv_endusr_partno: TextView = itemView.findViewById(R.id.tv_endusr_partno)
        val tv_endusr_lotno: TextView = itemView.findViewById(R.id.tv_endusr_lotno)
        val tv_label_qty: TextView = itemView.findViewById(R.id.tv_label_qty)
        val tv_confirm_result: TextView = itemView.findViewById(R.id.tv_confirm_result)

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
        val Red =  "#FF1744"
        val Teal800 = "#00695C"
        holder.tv_mfg_partno.text = currentItem.MfgPartNo
        holder.tv_mfg_lotno.text = currentItem.MfgLotNo
        holder.tv_endusr_partno.text = currentItem.CustPartNo
        holder.tv_endusr_lotno.text = currentItem.CustLotNo
        holder.tv_label_qty.text = "%,d".format(Locale.US,currentItem.Qty)
        holder.tv_confirm_result.text = currentItem.Result

        if (currentItem.Result == "OK") {
            holder.tv_mfg_partno.setTextColor(Color.parseColor(Teal800))
            holder.tv_mfg_lotno.setTextColor(Color.parseColor(Teal800))
            holder.tv_endusr_partno.setTextColor(Color.parseColor(Teal800))
            holder.tv_endusr_lotno.setTextColor(Color.parseColor(Teal800))
            holder.tv_label_qty.setTextColor(Color.parseColor(Teal800))
            holder.tv_confirm_result.setTextColor(Color.parseColor(Teal800))
        }
        else {
            holder.tv_mfg_partno.setTextColor(Color.parseColor(Red))
            holder.tv_mfg_lotno.setTextColor(Color.parseColor(Red))
            holder.tv_endusr_partno.setTextColor(Color.parseColor(Red))
            holder.tv_endusr_lotno.setTextColor(Color.parseColor(Red))
            holder.tv_label_qty.setTextColor(Color.parseColor(Red))
            holder.tv_confirm_result.setTextColor(Color.parseColor(Red))
        }
    }

}