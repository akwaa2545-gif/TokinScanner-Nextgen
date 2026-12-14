package com.sungsan.thaiscannerv1

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewTreeObserver
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/** Displays the active scan step without changing input focus or scanner state. */
class ScanStatusView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    private var carton: EditText? = null
    private var barcode: EditText? = null
    private var request: TextView? = null
    private var required: TextView? = null
    private var picked: TextView? = null
    private var checks: RecyclerView? = null
    private var previousStep: String? = null
    private var currentTone: Int? = null
    private val update = ViewTreeObserver.OnPreDrawListener {
        updateStatus()
        true
    }

    init {
        typeface = ResourcesCompat.getFont(context, R.font.lato_regular)
        textSize = 13f
        includeFontPadding = false
        setTextColor(ContextCompat.getColor(context, R.color.ui_ink))
        compoundDrawablePadding = dp(6)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        isFocusable = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        carton = rootView.findViewById(R.id.EditTextCartonNo)
        barcode = rootView.findViewById(R.id.EditTextBarcode)
        request = rootView.findViewById(R.id.tv_pk_no)
        required = rootView.findViewById(R.id.tv_total_qty)
        picked = rootView.findViewById(R.id.tv_ttl_pickqty)
        checks = rootView.findViewById(R.id.rcv_label)
        viewTreeObserver.addOnPreDrawListener(update)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(update)
        animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun updateStatus() {
        val active = rootView.findFocus() as? EditText
        val cartonReady = carton?.let { it.isEnabled && it.isShown } == true
        val ready = hasWindowFocus() && active != null && active.isEnabled && active.isShown &&
            (active == carton || active == barcode)
        val completed = hasWindowFocus() && !cartonReady && barcode?.isEnabled == false &&
            !request?.text.isNullOrBlank() && totalsComplete()
        val step = currentStep(cartonReady)
        val status = when {
            completed -> "Done"
            ready && !cartonReady -> step.orEmpty()
            ready -> ""
            else -> "Wait"
        }
        val tone = when {
            completed -> R.color.ui_ready
            !ready -> R.color.ui_pending
            else -> null
        }
        if (text.toString() != status) text = status
        val targetVisibility = if (status.isEmpty()) View.GONE else View.VISIBLE
        if (visibility != targetVisibility) visibility = targetVisibility
        if (tone != currentTone) setTone(tone)
        if (ready && previousStep != null && step != previousStep && animationsEnabled()) {
            alpha = 0.55f
            animate().alpha(1f).setDuration(220L).start()
        }
        previousStep = step
    }

    private fun currentStep(cartonReady: Boolean): String? = when {
        cartonReady -> "Carton No"
        checks != null -> {
            val labels = (checks?.adapter as? LabelDataAdapter)?.confirmData
            if (labels?.lastOrNull()?.Result?.isBlank() == true) "KEMET label" else "TOKIN label"
        }
        request != null -> if (request?.text.isNullOrBlank()) "Request No" else "Lot No"
        else -> null
    }

    private fun totalsComplete(): Boolean {
        val expected = required?.text.toString().replace(",", "").toLongOrNull() ?: return false
        val accepted = picked?.text.toString().replace(",", "").toLongOrNull() ?: return false
        return expected > 0 && accepted == expected
    }

    private fun setTone(tone: Int?) {
        currentTone = tone
        val indicator = tone?.let { color ->
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(context, color))
                setBounds(0, 0, dp(8), dp(8))
            }
        }
        setCompoundDrawablesRelative(indicator, null, null, null)
    }

    private fun animationsEnabled(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}

/** Styles the existing native action views from their current visibility and enabled states. */
class ScannerActionBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private data class Action(val icon: ImageView, val label: TextView, val activeColor: Int)
    private lateinit var actions: List<Action>
    private var clearIllustrationSet = false
    private val disabledColor = ContextCompat.getColor(context, R.color.ui_muted)
    private val update = ViewTreeObserver.OnPreDrawListener {
        refreshAppearance()
        true
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        val lotScreen = findViewById<View>(R.id.lot_home_action) != null
        val ink = ContextCompat.getColor(context, if (lotScreen) R.color.lot_home else R.color.ui_ink)
        val clear = if (lotScreen) ContextCompat.getColor(context, R.color.lot_clear) else ink
        val white = ContextCompat.getColor(context, R.color.ui_paper)
        actions = listOf(
            Action(findViewById(R.id.btn_home), findViewById(R.id.txt_Home), ink),
            Action(findViewById(R.id.btn_cLear), findViewById(R.id.txt_Clear), clear),
            Action(findViewById(R.id.btn_save), findViewById(R.id.txt_save), white),
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(update)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(update)
        super.onDetachedFromWindow()
    }

    private fun refreshAppearance() {
        if (!clearIllustrationSet) {
            actions[1].icon.setImageResource(R.drawable.ui_broom)
            clearIllustrationSet = true
        }
        for ((icon, label, activeColor) in actions) {
            val container = icon.parent as View
            val visibility = if (icon.visibility == View.GONE) View.GONE else View.VISIBLE
            if (container.visibility != visibility) container.visibility = visibility
            val color = if (icon.isEnabled) activeColor else disabledColor
            if (label.currentTextColor != color) {
                label.setTextColor(color)
                icon.setColorFilter(color)
            }
        }
    }
}
