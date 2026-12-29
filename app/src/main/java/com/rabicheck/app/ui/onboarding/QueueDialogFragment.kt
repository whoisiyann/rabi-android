package com.rabicheck.app.ui.onboarding

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.DialogFragment
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogQueueBinding

class QueueDialogFragment : DialogFragment(R.layout.dialog_queue) {
    // Connect close buttons
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogQueueBinding.bind(view)
        binding.close.setOnClickListener { dismiss() }
        binding.dismissAnswer.setOnClickListener { dismiss() }
        requireDialog().setCanceledOnTouchOutside(true)
    }

    // Size queue dialog
    override fun onStart() {
        super.onStart()
        val margin = resources.getDimensionPixelSize(R.dimen.answer_margin)
        val width = resources.displayMetrics.widthPixels - 2 * margin
        val maxWidth = resources.getDimensionPixelSize(R.dimen.answer_width)
        val window = requireDialog().window
        if (window != null) {
            window.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            window.setLayout(minOf(width, maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
            window.setDimAmount(0.8f)
        }
    }
}
