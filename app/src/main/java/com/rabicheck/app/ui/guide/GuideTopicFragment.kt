package com.rabicheck.app.ui.guide

import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentGuideTopicBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openBiteCenterMap
import com.rabicheck.app.ui.onboarding.openLink
import com.rabicheck.app.ui.onboarding.openRabiesSource
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.ui.posts.postsLanguage
import com.rabicheck.app.viewmodel.posts.PostsViewModel
import com.rabicheck.app.viewmodel.posts.ReaderState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal fun Fragment.openGuideTopic(topic: String, id: String? = null) {
    openScreen(R.id.guide_topic, Bundle().apply {
        putString("topic", topic)
        putString("guideId", id)
    })
}

class GuideTopicFragment : Fragment(R.layout.fragment_guide_topic) {
    private val model by activityViewModels<PostsViewModel>()
    private var preview = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preview = BuildConfig.DEBUG && savedInstanceState?.getBoolean("preview") == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("preview", preview)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentGuideTopicBinding.bind(view)
        val topic = requireNotNull(requireArguments().getString("topic"))
        val guideId = requireArguments().getString("guideId")
        val attempts = MutableStateFlow(0)
        with(binding) {
            root.applyOnboardingInsets()
            topicBack.setOnClickListener { findNavController().popBackStack() }
            topicHeading.setText(if (topic == "ADVICE") R.string.topic_advice else R.string.guide_myths)
            ViewCompat.setAccessibilityHeading(topicHeading, true)
            topicCenters.setOnClickListener { openBiteCenterMap() }
            topicRetry.setOnClickListener { attempts.value++ }
            topicPreview.setOnClickListener {
                preview = true
                attempts.value++
            }
            topicChecker.setOnClickListener {
                if (BuildConfig.DEBUG && !topicStatus.isVisible) showCheckerNotice()
                else openScreen(R.id.topic_first_aid)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                attempts.collectLatest {
                    if (preview) {
                        binding.showPreview(topic, ::openRabiesSource)
                    } else {
                        model.reader(postsLanguage(), topic, guideId).collect { state ->
                            binding.renderTopic(topic, guideId == null, state, ::openLink)
                        }
                    }
                }
            }
        }
    }

    private fun showCheckerNotice() {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.topic_no_checker)
            .setPositiveButton(R.string.aid_heading) { _, _ -> openScreen(R.id.topic_first_aid) }
            .setNegativeButton(R.string.queue_close, null)
            .show()
    }
}
