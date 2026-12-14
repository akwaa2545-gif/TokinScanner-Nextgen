package com.sungsan.thaiscannerv1

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import kotlin.math.roundToInt

internal enum class ScannerNoticeTone(@ColorRes val ink: Int, @DrawableRes val icon: Int) {
    ERROR(R.color.ui_error, R.drawable.scanner_notice_error),
    DONE(R.color.Teal800, R.drawable.ic_check_circle_outline),
    CONFIRM(R.color.ui_header, R.drawable.ic_info_outline),
}

internal class ScannerNotice(
    private val context: Context,
    title: String,
    message: String,
    private val tone: ScannerNoticeTone,
) {
    private val content = LayoutInflater.from(context).inflate(R.layout.scanner_notice_content, null)

    val builder: AlertDialog.Builder = AlertDialog.Builder(context)
        .setView(content)
        .setCancelable(false)

    init {
        val ink = ContextCompat.getColor(context, tone.ink)
        content.findViewById<TextView>(R.id.scanner_notice_title).apply {
            text = title
            setTextColor(ink)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        content.findViewById<TextView>(R.id.scanner_notice_message).text = message
        content.findViewById<ImageView>(R.id.scanner_notice_icon).apply {
            setImageResource(tone.icon)
            imageTintList = ColorStateList.valueOf(ink)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ColorUtils.blendARGB(
                    ContextCompat.getColor(context, R.color.ui_paper),
                    ink,
                    0.09f,
                ))
            }
        }
        ViewCompat.setAccessibilityPaneTitle(content, title)
    }

    fun show() {
        val dialog = builder.create()
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(R.drawable.scanner_notice_panel)
            val availableWidth = context.resources.displayMetrics.widthPixels - context.dp(28)
            val width = minOf(availableWidth, context.dp(284))
            if (width > 0) setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
        val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val isConfirmation = negative?.visibility == View.VISIBLE && positive?.visibility == View.VISIBLE
        listOfNotNull(negative, positive).filter { it.visibility == View.VISIBLE }.forEach { button ->
            when {
                !isConfirmation -> styleAction(button, R.drawable.ui_save_button, R.color.ui_paper)
                button === negative -> styleAction(button, R.drawable.scanner_notice_danger_button, R.color.ui_paper)
                else -> styleAction(button, R.drawable.ui_action_button, R.color.ui_ink)
            }
        }

        if (tone == ScannerNoticeTone.ERROR) {
            playScannerNoticeSound(context, ScannerNoticeSound.ERROR)
        }
    }

    private fun styleAction(button: Button, @DrawableRes appearance: Int, @ColorRes ink: Int) {
        button.isAllCaps = false
        button.minimumHeight = context.dp(48)
        button.minHeight = context.dp(48)
        button.minWidth = context.dp(80)
        button.textSize = 15f
        button.setTypeface(ResourcesCompat.getFont(context, R.font.lato_regular), Typeface.BOLD)
        button.backgroundTintList = null
        button.setBackgroundResource(appearance)
        button.setTextColor(ContextCompat.getColor(context, ink))
    }
}

internal class ScannerNoticeMessageScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ScrollView(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val cap = minOf(context.dp(168), resources.displayMetrics.heightPixels * 2 / 5)
        val parentHeight = MeasureSpec.getSize(heightMeasureSpec)
        val height = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            cap
        } else {
            minOf(parentHeight, cap)
        }
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST))
    }
}

private fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
