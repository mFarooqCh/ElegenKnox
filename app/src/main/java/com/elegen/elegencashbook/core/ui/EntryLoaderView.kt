package com.elegen.elegencashbook.core.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.AnimatedVectorDrawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import com.elegen.elegencashbook.R

/**
 * Brand loader: the Entry E tile, static when idle, looping draw-in while [loading].
 * Falls back to the static mark when the user has animations turned off — the loop's first
 * frame is an empty tile, so starting it there would show nothing.
 */
class EntryLoaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatImageView(context, attrs) {

    var loading: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            sync()
        }

    init {
        setImageResource(R.drawable.ic_entry_e_tile)
        contentDescription = context.getString(R.string.app_name)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sync()
    }

    // Infinite AVDs keep the RenderThread busy if left running off-screen.
    override fun onDetachedFromWindow() {
        (drawable as? AnimatedVectorDrawable)?.stop()
        super.onDetachedFromWindow()
    }

    private fun sync() {
        val animate = loading && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()
        val current = drawable as? AnimatedVectorDrawable
        if (animate) {
            if (current?.isRunning == true) return
            val avd = ContextCompat.getDrawable(context, R.drawable.avd_loader_entry_e) as AnimatedVectorDrawable
            setImageDrawable(avd)
            avd.start()
        } else if (current != null) {
            current.stop()
            setImageResource(R.drawable.ic_entry_e_tile)
        }
    }
}
