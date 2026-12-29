package com.rabicheck.app.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentTourBinding
import com.rabicheck.app.viewmodel.onboarding.TourStep
import com.rabicheck.app.viewmodel.onboarding.TourViewModel
import kotlinx.coroutines.launch

class TourFragment : Fragment(R.layout.fragment_tour) {
    private val model by viewModels<TourViewModel>()

    // Prepare tour controls
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentTourBinding.bind(view)
        binding.root.applyOnboardingInsets()
        val content = binding.content
        content.steps.setMeasureAllChildren(false)
        content.steps.displayedChild = model.step.value.ordinal
        content.steps.setInAnimation(requireContext(), R.anim.onboarding_in)
        content.steps.setOutAnimation(requireContext(), R.anim.onboarding_out)
        binding.firstAid.setOnClickListener { openScreen(R.id.aid) }
        binding.header.skip.setOnClickListener { openScreen(R.id.location) }
        content.quick.askWash.setOnClickListener { openScreen(R.id.aid) }
        content.quick.askQueue.setOnClickListener { openScreen(R.id.queue) }
        binding.next.setOnClickListener {
            if (!model.next()) openScreen(R.id.location)
        }
        binding.back.setOnClickListener { goBack() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { goBack() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.step.collect { step ->
                    if (content.steps.displayedChild != step.ordinal) {
                        content.steps.displayedChild = step.ordinal
                        content.root.scrollTo(0, 0)
                    }
                    binding.header.progress.apply {
                        progress = step.ordinal + 1
                        contentDescription = getString(R.string.tour_progress, progress)
                    }
                    val finalStep = step == TourStep.QUICK_ACTIONS
                    val buttonLabel = if (finalStep) R.string.tour_finish else R.string.tour_next
                    binding.next.setText(buttonLabel)
                }
            }
        }
    }

    // Return one step
    private fun goBack() {
        if (!model.back()) findNavController().popBackStack()
    }
}
