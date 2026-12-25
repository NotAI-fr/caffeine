package fr.notai.caffeine

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.NumberPicker

/** The time buttons, plus wheels for a custom time that open below them. */
class TimeChooser(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {

    /** A time button was tapped, or the custom wheels were opened or moved. */
    var onChosen: (minutes: Int) -> Unit = {}

    /** Called just before the custom wheels open or close, to animate the change. */
    var onCustomToggled: (open: Boolean) -> Unit = {}

    private val presets: Map<Int, Button>
    private val custom: Button
    private val panel: View
    private val hours: NumberPicker
    private val minutes: NumberPicker

    /** The time on the wheels: 1 minute up to 23 h 59 min. */
    private var customMinutes: Int
        get() = (hours.value * 60 + minutes.value).coerceAtLeast(1)
        set(value) {
            hours.value = value / 60
            minutes.value = value % 60
        }

    init {
        orientation = VERTICAL
        inflate(context, R.layout.time_chooser, this)
        presets = mapOf(
            5 to findViewById(R.id.minutes_5),
            15 to findViewById(R.id.minutes_15),
            30 to findViewById(R.id.minutes_30),
            60 to findViewById(R.id.minutes_60),
            NO_LIMIT to findViewById(R.id.no_limit),
        )
        custom = findViewById(R.id.custom)
        panel = findViewById(R.id.custom_panel)
        hours = findViewById(R.id.hours)
        minutes = findViewById(R.id.minutes)

        presets.forEach { (value, button) ->
            if (button.text.isEmpty()) button.text = context.durationText(value)
            button.setOnClickListener {
                select(value)
                onChosen(value)
            }
        }
        custom.setOnClickListener {
            select(customMinutes, asCustom = true)
            onChosen(customMinutes)
        }

        hours.maxValue = 23
        minutes.maxValue = 59
        minutes.setFormatter { "%02d".format(it) }
        customMinutes = Settings(context).customMinutes
        for (wheel in listOf(hours, minutes)) {
            wheel.setOnValueChangedListener { _, _, _ -> onChosen(customMinutes) }
            wheel.setOnScrollListener { _, state ->
                if (state == NumberPicker.OnScrollListener.SCROLL_STATE_IDLE) skipZero()
            }
        }
    }

    val isCustomOpen get() = panel.visibility == VISIBLE

    /** Finishes a number that is still being typed, then returns the custom time. */
    fun commitCustom(): Int {
        hours.clearFocus()
        minutes.clearFocus()
        skipZero()
        return customMinutes
    }

    /** Highlights [value]. A value without its own button shows as custom. */
    fun select(value: Int, asCustom: Boolean = value !in presets) {
        presets.forEach { (preset, button) -> button.isSelected = !asCustom && preset == value }
        custom.isSelected = asCustom
        if (asCustom) customMinutes = value
        if (asCustom != isCustomOpen) {
            onCustomToggled(asCustom)
            panel.visibility = if (asCustom) VISIBLE else GONE
        }
    }

    private fun skipZero() {
        if (hours.value == 0 && minutes.value == 0) minutes.value = 1
    }
}
