package com.sungsan.thaiscannerv1

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton

internal object WorkbenchUi {
    fun bind(activity: MainActivity) {
        val bars = WorkbenchBars(activity)
        val workbench = activity.findViewById<View>(R.id.workbench_pane)
        val options = activity.findViewById<View>(R.id.workbench_options_pane)
        val workbenchHeader = activity.findViewById<View>(R.id.appbar_layout)
        val optionsHeader = activity.findViewById<View>(R.id.workbench_options_title)
        val scroll = activity.findViewById<ScrollView>(R.id.workbench_scroll)
        val workbenchTab = activity.findViewById<MaterialButton>(R.id.workbench_tab)
        val optionsTab = activity.findViewById<MaterialButton>(R.id.workbench_options_tab)
        val area = activity.findViewById<View>(R.id.workbench_area)
        val location = activity.findViewById<TextView>(R.id.workbench_location)
        val locationGroup = activity.findViewById<RadioGroup>(R.id.radioGrp)
        val samePart = activity.findViewById<CheckBox>(R.id.cb_SamePartNo)
        val optionsSamePart = activity.findViewById<CheckBox>(R.id.workbench_options_same_part)
        val activeColor = activity.getColor(R.color.workbench_active)
        val inactiveColor = activity.getColor(R.color.ui_muted)

        restoreAndSaveSettings(activity, locationGroup, samePart)

        ViewCompat.setAccessibilityPaneTitle(workbench, "Workbench")
        ViewCompat.setAccessibilityPaneTitle(options, "Options")

        fun updateLocation() {
            val selected = locationGroup.findViewById<RadioButton>(locationGroup.checkedRadioButtonId)
            val label = selected?.text ?: "Select"
            location.text = label
            area.contentDescription = "Work area, $label"
        }

        fun showOptions(open: Boolean) {
            if (open) optionsSamePart.isChecked = samePart.isChecked
            updateLocation()
            workbench.isVisible = !open
            workbenchHeader.isVisible = !open
            options.isVisible = open
            optionsHeader.isVisible = open
            updateTab(workbenchTab, !open, activeColor, inactiveColor)
            updateTab(optionsTab, open, activeColor, inactiveColor)
            bars.select(open)
            scroll.scrollTo(0, 0)
        }

        area.setOnClickListener { showOptions(true) }
        workbenchTab.setOnClickListener { showOptions(false) }
        optionsTab.setOnClickListener { showOptions(true) }
        optionsSamePart.setOnCheckedChangeListener { _, checked -> samePart.isChecked = checked }
        activity.findViewById<View>(R.id.workbench_options_exit).setOnClickListener {
            activity.findViewById<View>(R.id.cardView_Exit).performClick()
        }
        showOptions(false)
        area.post { updateLocation() }
    }

    private fun restoreAndSaveSettings(activity: MainActivity, locationGroup: RadioGroup, samePart: CheckBox) {
        val preferences = activity.getPreferences(Context.MODE_PRIVATE)
        val areas = mapOf(
            "PD" to R.id.rdo_prod,
            "QA" to R.id.rdo_qa,
            "WH" to R.id.rdo_warehouse,
        )

        preferences.getString("work_area", null)?.let(areas::get)?.let(locationGroup::check)
        samePart.isChecked = preferences.getBoolean("same_part_no_only", samePart.isChecked)

        for ((code, viewId) in areas) {
            val area = locationGroup.findViewById<RadioButton>(viewId)
            area.setOnCheckedChangeListener { _, checked ->
                if (checked) preferences.edit().putString("work_area", code).apply()
            }
        }
        samePart.setOnCheckedChangeListener { _, checked ->
            preferences.edit().putBoolean("same_part_no_only", checked).apply()
        }
    }

    private fun updateTab(tab: MaterialButton, selected: Boolean, activeColor: Int, inactiveColor: Int) {
        val color = if (selected) activeColor else inactiveColor
        tab.isSelected = selected
        tab.setTextColor(color)
        tab.paint.isFakeBoldText = selected
        tab.iconTint = ColorStateList.valueOf(color)
    }
}
