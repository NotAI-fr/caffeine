package fr.notai.caffeine

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import android.widget.Toast

/** The small popup that opens when the tile is held. */
class PopupActivity : Activity() {

    private lateinit var outside: ViewGroup
    private lateinit var card: ViewGroup
    private lateinit var start: View
    private lateinit var chooser: TimeChooser
    private var collapsedMargin = 0
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_popup)
        outside = findViewById(R.id.outside)
        card = findViewById(R.id.card)
        start = findViewById(R.id.start)
        chooser = findViewById(R.id.chooser)

        outside.setOnClickListener { close() }
        onBackInvokedDispatcher.registerOnBackInvokedCallback(0, ::close)

        chooser.onChosen = { minutes -> if (!chooser.isCustomOpen) keepOn(minutes) }
        chooser.onCustomToggled = ::showCustom
        start.isSelected = true
        start.setOnClickListener {
            val minutes = chooser.commitCustom()
            Settings(this).customMinutes = minutes
            keepOn(minutes)
        }

        card.alpha = 0f
        card.translationY = 48 * resources.displayMetrics.density
        card.post {
            leaveRoomForCustom()
            card.animate().alpha(1f).translationY(0f).setDuration(260).setInterpolator(OvershootInterpolator(1f))
        }
    }

    override fun onResume() {
        super.onResume()
        val session = KeepAwakeService.session
        findViewById<TextView>(R.id.status).text = when {
            session == null -> getString(R.string.popup_choose)
            else -> session.leftMs?.let(::timeLeftText) ?: getString(R.string.popup_on_no_limit)
        }
    }

    /**
     * Lifts the card by the height the custom wheels will need, so that opening
     * them grows the card downwards and no button moves.
     */
    private fun leaveRoomForCustom() {
        if (chooser.isCustomOpen) return
        val collapsed = card.height
        val panel = findViewById<View>(R.id.custom_panel)
        setVisible(true, panel, start)
        card.measure(
            View.MeasureSpec.makeMeasureSpec(card.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val extra = card.measuredHeight - collapsed
        setVisible(false, panel, start)
        collapsedMargin = baseMargin + extra.coerceIn(0, (card.top - baseMargin).coerceAtLeast(0))
        setCardBottomMargin(collapsedMargin)
    }

    private fun showCustom(open: Boolean) {
        outside.animateNextLayout()
        setVisible(open, start)
        setCardBottomMargin(if (open) baseMargin else collapsedMargin)
    }

    private val baseMargin get() = (16 * resources.displayMetrics.density).toInt()

    private fun setCardBottomMargin(margin: Int) {
        val params = card.layoutParams as ViewGroup.MarginLayoutParams
        params.bottomMargin = margin
        card.layoutParams = params
    }

    private fun setVisible(visible: Boolean, vararg views: View) =
        views.forEach { it.visibility = if (visible) View.VISIBLE else View.GONE }

    private fun keepOn(minutes: Int) {
        if (closing) return
        KeepAwakeService.start(this, minutes)
        val message = if (minutes == NO_LIMIT) {
            getString(R.string.toast_on)
        } else {
            getString(R.string.toast_on_for, durationText(minutes))
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        close()
    }

    private fun close() {
        if (closing) return
        closing = true
        card.animate().alpha(0f).translationY(card.height / 8f).setDuration(140).setInterpolator(easeOut)
            .withEndAction { finish() }
    }
}
