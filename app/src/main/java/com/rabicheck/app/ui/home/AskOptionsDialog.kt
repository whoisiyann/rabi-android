package com.rabicheck.app.ui.home

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogAskOptionsBinding
import com.rabicheck.app.databinding.ViewAskPromptBinding
import com.rabicheck.app.ui.onboarding.openRabiesSource

class AskOptionsDialog : BottomSheetDialogFragment(R.layout.dialog_ask_options) {
    private var moreExamples = false

    // Expand options panel
    override fun onStart() {
        super.onStart()
        val sheet = requireDialog() as BottomSheetDialog
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    // Prepare question options
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        moreExamples = savedInstanceState?.getBoolean(MORE) == true
        val about = requireArguments().getBoolean(ABOUT)
        with(DialogAskOptionsBinding.bind(view)) {
            close.setOnClickListener { dismiss() }
            title.setText(if (about) R.string.ask_about else R.string.ask_examples)
            aboutRabi.isVisible = about
            prompts.isVisible = !about
            more.isVisible = !about
            typeOwn.isVisible = !about
            if (about) {
                source.setOnClickListener { openRabiesSource() }
                done.setOnClickListener { dismiss() }
            } else {
                showPrompts()
                more.setOnClickListener {
                    moreExamples = !moreExamples
                    showPrompts()
                    root.scrollTo(0, 0)
                }
                typeOwn.setOnClickListener { insertPrompt(null) }
            }
        }
    }

    // Save example selection
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(MORE, moreExamples)
    }

    // Show sample questions
    private fun DialogAskOptionsBinding.showPrompts() {
        more.setText(if (moreExamples) R.string.ask_initial else R.string.ask_more)
        prompts.removeAllViews()
        val items = if (moreExamples) R.array.ask_more_samples else R.array.ask_samples
        for (sample in resources.getStringArray(items)) {
            val button = ViewAskPromptBinding.inflate(layoutInflater, prompts, true).root
            button.text = sample
            button.setOnClickListener { insertPrompt(sample) }
        }
    }

    // Return selected question
    private fun insertPrompt(text: String?) {
        val result = Bundle()
        result.putString(PROMPT, text)
        parentFragmentManager.setFragmentResult(PROMPT, result)
        dismiss()
    }

    companion object {
        const val PROMPT = "prompt"
        const val ABOUT = "about"
        private const val MORE = "more"
    }
}
