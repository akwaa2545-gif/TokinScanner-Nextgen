package com.sungsan.thaiscannerv1

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.View
import android.view.ViewTreeObserver
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView

internal enum class LotStage(val label: String, val icon: Int) {
    CARTON("Carton No", R.drawable.lot_carton),
    REQUEST("Request No", R.drawable.lot_request),
    LOT("Lot No", R.drawable.lot_stack),
    WAIT("Wait", 0),
    DONE("Done", R.drawable.lot_tick),
}

internal fun lotStage(
    cartonReady: Boolean,
    barcodeReady: Boolean,
    hasRequest: Boolean,
    barcodeDisabled: Boolean,
    matched: Boolean,
) = when {
    cartonReady -> LotStage.CARTON
    barcodeDisabled && hasRequest && matched -> LotStage.DONE
    !barcodeReady -> LotStage.WAIT
    hasRequest -> LotStage.LOT
    else -> LotStage.REQUEST
}

private fun quantity(label: String): Int = label.replace(",", "").toIntOrNull() ?: 0

internal fun lotTotalsMatch(required: String, picked: String): Boolean {
    val total = quantity(required)
    return total > 0 && total == quantity(picked)
}

internal fun lotProgress(required: String, picked: String): Int {
    val total = quantity(required)
    if (total <= 0) return 0
    return (quantity(picked).coerceIn(0, total) * 1000L / total).toInt()
}

/** Mirrors the existing input and quantity views. Never controls scan focus or acceptance. */
class LotStageView(context: Context, attrs: AttributeSet) : AppCompatTextView(context, attrs) {
    private lateinit var barcode: EditText
    private var carton: EditText? = null
    private lateinit var label: TextView
    private lateinit var required: TextView
    private lateinit var picked: TextView
    private lateinit var request: TextView
    private lateinit var list: RecyclerView
    private lateinit var empty: View
    private lateinit var progress: ProgressBar
    private lateinit var layout: LotRequestLayout
    private var stage: LotStage? = null
    private var lastStep: LotStage? = null
    private var showingCarton: Boolean? = null
    private var previousRequired: String? = null
    private var previousPicked: String? = null
    private var totalsMatch = false

    private val update = ViewTreeObserver.OnPreDrawListener {
        val count = list.adapter?.itemCount ?: 0
        empty.isVisible = count == 0
        layout.fit(count)
        updateProgress()
        updateStage()
        true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val root = rootView
        barcode = root.findViewById(R.id.EditTextBarcode)
        carton = root.findViewById(R.id.EditTextCartonNo)
        label = root.findViewById(R.id.label1)
        request = root.findViewById(R.id.tv_pk_no)
        required = root.findViewById(R.id.tv_total_qty)
        picked = root.findViewById(R.id.tv_ttl_pickqty)
        progress = root.findViewById(R.id.lot_progress)
        list = root.findViewById(R.id.pk_recyclerView)
        empty = root.findViewById(R.id.lot_empty)
        layout = LotRequestLayout(root)
        viewTreeObserver.addOnPreDrawListener(update)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(update)
        animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun updateProgress() {
        val total = required.text.toString()
        val accepted = picked.text.toString()
        if (total == previousRequired && accepted == previousPicked) return
        val animate = previousRequired == total && startupMotionEnabled(context)
        previousRequired = total
        previousPicked = accepted
        totalsMatch = lotTotalsMatch(total, accepted)
        val tint = if (totalsMatch) R.color.lot_progress_done else R.color.lot_progress_active
        progress.progressTintList = ColorStateList.valueOf(ContextCompat.getColor(context, tint))
        progress.setProgress(lotProgress(total, accepted), animate)
        val ink = when {
            totalsMatch -> R.color.lot_complete
            quantity(accepted) > 0 -> R.color.lot_open
            else -> R.color.lot_ink
        }
        picked.setTextColor(ContextCompat.getColor(context, ink))
    }

    private fun updateStage() {
        val showCarton = carton?.let { it.isShown && it.isEnabled } == true
        if (showingCarton != showCarton) {
            showingCarton = showCarton
            label.text = if (showCarton) "Carton No :" else "Scan here :"
            label.labelFor = if (showCarton) R.id.EditTextCartonNo else R.id.EditTextBarcode
            barcode.importantForAccessibility = if (showCarton) IMPORTANT_FOR_ACCESSIBILITY_NO else IMPORTANT_FOR_ACCESSIBILITY_AUTO
        }
        val next = lotStage(
            cartonReady = showCarton && hasWindowFocus() && carton?.hasFocus() == true,
            barcodeReady = hasWindowFocus() && barcode.isEnabled && barcode.isShown && barcode.hasFocus(),
            hasRequest = request.text.isNotBlank(),
            barcodeDisabled = !barcode.isEnabled && !showCarton,
            matched = totalsMatch,
        )
        if (next == stage) return
        // A dialog temporarily suspends input. Resuming the same step is not a new scan.
        val transition = next != LotStage.WAIT && lastStep != null && next != lastStep
        if (next != LotStage.WAIT) lastStep = next
        stage = next
        text = next.label
        setCompoundDrawablesRelativeWithIntrinsicBounds(next.icon, 0, 0, 0)
        val done = next == LotStage.DONE
        barcode.hint = if (done) "Done" else "Scan barcode here"
        barcode.isActivated = done
        barcode.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (done) R.drawable.lot_tick else R.drawable.lot_barcode, 0, 0, 0,
        )
        animate().cancel()
        if (transition && startupMotionEnabled(context)) {
            translationX = resources.displayMetrics.density * 7f
            alpha = 0.5f
            animate().translationX(0f).alpha(1f).setDuration(220L).start()
        } else {
            translationX = 0f
            alpha = 1f
        }
    }
}
