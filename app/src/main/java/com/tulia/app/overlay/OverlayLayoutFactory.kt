package com.tulia.app.overlay

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.tulia.app.R

internal object OverlayLayoutFactory {

    fun create(context: Context): OverlayViews {
        val root = FrameLayout(context).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.overlay_background))
            isClickable = true
            isFocusable = true
            importantForAccessibility = FrameLayout.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }

        val title = TextView(context).apply {
            text = context.getString(R.string.pause_message)
            setTextColor(ContextCompat.getColor(context, R.color.overlay_subtext))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            gravity = Gravity.CENTER
        }

        val countdown = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.overlay_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 96f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
        }

        column.addView(title)
        column.addView(countdown)
        root.addView(column)

        return OverlayViews(root = root, countdownText = countdown)
    }
}

internal data class OverlayViews(
    val root: FrameLayout,
    val countdownText: TextView,
)
