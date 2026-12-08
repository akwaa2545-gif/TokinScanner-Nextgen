package com.sungsan.thaiscannerv1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class ProductAdapter(var productList: ArrayList<ProductList>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val VIEW_TYPE_NORMAL = 0
        const val VIEW_TYPE_DIVIDER = 1
    }

    class LotViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tv_PartNo: TextView = itemView.findViewById(R.id.product_partno)
        val tv_LotNo: TextView = itemView.findViewById(R.id.product_lotno)
        val tv_Qty: TextView = itemView.findViewById(R.id.product_qty)
        val tv_BoxID: TextView = itemView.findViewById(R.id.product_boxid)
    }

    class DividerViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)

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
        }
        // DividerViewHolder has no dynamic data — the label is static in XML
    }
}