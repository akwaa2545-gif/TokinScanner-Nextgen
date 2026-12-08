package com.sungsan.thaiscannerv1

import android.annotation.SuppressLint
import android.graphics.Color
import android.provider.CalendarContract.Colors
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class PickingAdapter(var pickingList:ArrayList<PickingList>): RecyclerView.Adapter<PickingAdapter.PickViewHolder>() {
    class PickViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val pk_SeqNo: TextView = itemView.findViewById(R.id.pk_SeqNo)
        val pk_LotNo: TextView = itemView.findViewById(R.id.pk_LotNo)
        val pk_ReqQty: TextView = itemView.findViewById(R.id.pk_ReqQty)
        val pk_PickQty: TextView = itemView.findViewById(R.id.pk_PickQty)
        val pk_RemainQty: TextView = itemView.findViewById(R.id.pk_RemainQty)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PickViewHolder {
        val itemView =
            LayoutInflater.from(parent.context).inflate(R.layout.packing_list, parent, false)
        return PickViewHolder(itemView)
    }

    override fun getItemCount(): Int {
        return pickingList.size
    }

    override fun onBindViewHolder(holder: PickViewHolder, position: Int) {
        val currentItem = pickingList[position]
        val Red =  "#FF1744"
        val Teal800 = "#00695C"
        holder.pk_SeqNo.text = currentItem.SeqNo.toString()
        holder.pk_LotNo.text = currentItem.LotNo
        holder.pk_ReqQty.text = "%,d".format(Locale.US,currentItem.ReqQty)
        holder.pk_PickQty.text = "%,d".format(Locale.US,currentItem.PickQty)
        holder.pk_RemainQty.text = "%,d".format(Locale.US,currentItem.RemainQty)
        if (currentItem.RemainQty.toInt() == 0){
            holder.pk_SeqNo.setTextColor(Color.parseColor(Teal800))
            holder.pk_LotNo.setTextColor(Color.parseColor(Teal800))
            holder.pk_ReqQty.setTextColor(Color.parseColor(Teal800))
            holder.pk_PickQty.setTextColor(Color.parseColor(Teal800))
            holder.pk_RemainQty.setTextColor(Color.parseColor(Teal800))
        }
        else
        {
            holder.pk_SeqNo.setTextColor(Color.parseColor(Red))
            holder.pk_LotNo.setTextColor(Color.parseColor(Red))
            holder.pk_ReqQty.setTextColor(Color.parseColor(Red))
            holder.pk_PickQty.setTextColor(Color.parseColor(Red))
            holder.pk_RemainQty.setTextColor(Color.parseColor(Red))
        }
    }
}