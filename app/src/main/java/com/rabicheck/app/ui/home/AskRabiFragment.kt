package com.rabicheck.app.ui.home

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentAskRabiBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.home.AskDraftViewModel

class AskRabiFragment : Fragment(R.layout.fragment_ask_rabi) {
    private val draft by viewModels<AskDraftViewModel>()

    // Prepare question screen
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentAskRabiBinding.bind(view)
        val keyboard = WindowCompat.getInsetsController(requireActivity().window, view)
        val ime = WindowInsetsCompat.Type.ime()
        with(binding) {
            root.applyOnboardingInsets()
            ViewCompat.setOnApplyWindowInsetsListener(chat) { _, insets ->
                val keyboardHeight = insets.getInsets(ime).bottom
                val bottom = (keyboardHeight - root.paddingBottom).coerceAtLeast(0)
                if (chat.paddingBottom != bottom) {
                    chat.updatePadding(bottom = bottom)
                    if (bottom > 0) root.post { root.scrollTo(0, chat.height) }
                }
                insets
            }
            up.setOnClickListener {
                keyboard.hide(ime)
                findNavController().popBackStack()
            }
            firstAid.setOnClickListener {
                keyboard.hide(ime)
                openScreen(R.id.aid)
            }
            about.setOnClickListener { showOptions(about = true) }
            examples.setOnClickListener { showOptions(about = false) }
            question.doAfterTextChanged { text ->
                draft.question = text.toString()
                updateSendButton(draft.question.isNotBlank())
                notice.setText(R.string.ask_draft_notice)
            }
            question.setText(draft.question)
            question.setSelection(question.length())
            childFragmentManager.setFragmentResultListener(AskOptionsDialog.PROMPT, viewLifecycleOwner) { _, result ->
                val prompt = result.getString(AskOptionsDialog.PROMPT)
                if (prompt != null) {
                    question.setText(prompt)
                    question.setSelection(prompt.length)
                }
                question.requestFocus()
                question.post { keyboard.show(ime) }
            }
            send.setOnClickListener {
                keyboard.hide(ime)
                notice.setText(R.string.ask_unavailable)
                root.post { root.smoothScrollTo(0, notice.top) }
            }
        }
    }

    // Update send button
    private fun FragmentAskRabiBinding.updateSendButton(ready: Boolean) {
        val backgroundColor = if (ready) R.color.rabi_accent else R.color.rabi_panel
        val textColor = if (ready) R.color.rabi_button_ink else R.color.rabi_sub
        send.isEnabled = ready
        send.backgroundTintList = ColorStateList.valueOf(requireContext().getColor(backgroundColor))
        send.setTextColor(requireContext().getColor(textColor))
    }

    // Show question options
    private fun showOptions(about: Boolean) {
        if (childFragmentManager.findFragmentByTag(OPTIONS) != null) return
        val dialog = AskOptionsDialog()
        val options = Bundle()
        options.putBoolean(AskOptionsDialog.ABOUT, about)
        dialog.arguments = options
        dialog.showNow(childFragmentManager, OPTIONS)
    }

    private companion object {
        const val OPTIONS = "ask_options"
    }
}
