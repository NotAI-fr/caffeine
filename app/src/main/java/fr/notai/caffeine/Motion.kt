package fr.notai.caffeine

import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.ViewGroup
import android.view.animation.PathInterpolator

/** Quick start, soft landing. */
val easeOut = PathInterpolator(0.2f, 0f, 0f, 1f)

/** Animates the layout changes made right after this call. */
fun ViewGroup.animateNextLayout() {
    TransitionManager.beginDelayedTransition(
        this,
        TransitionSet()
            .addTransition(ChangeBounds())
            .addTransition(Fade())
            .setOrdering(TransitionSet.ORDERING_TOGETHER)
            .setInterpolator(easeOut)
            .setDuration(260),
    )
}
