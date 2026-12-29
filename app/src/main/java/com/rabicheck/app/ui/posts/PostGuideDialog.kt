package com.rabicheck.app.ui.posts

import android.app.Dialog
import android.os.Bundle
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.data.model.GuideItem
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.databinding.DialogPostGuideBinding
import com.rabicheck.app.ui.onboarding.openLink
import com.rabicheck.app.viewmodel.posts.PostsViewModel
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PostGuideDialog : DialogFragment() {
    private val model by activityViewModels<PostsViewModel>()

    // Show linked guide
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogPostGuideBinding.inflate(layoutInflater)
        val args = requireArguments()
        val id = requireNotNull(args.getString("guide"))
        val topic = requireNotNull(args.getString("topic"))
        val attempts = MutableStateFlow(0)
        binding.retry.setOnClickListener { attempts.value++ }
        ViewCompat.setAccessibilityHeading(binding.title, true)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                attempts.collectLatest {
                    binding.showMessage(R.string.posts_loading_guide)
                    try {
                        val guide = model.guide(postsLanguage(), topic, id)
                        if (guide == null) {
                            binding.showMessage(R.string.posts_missing_guide)
                            return@collectLatest
                        }
                        binding.title.isVisible = true
                        binding.title.text = guide.title
                        binding.body.text = formatGuide(guide.items)
                        binding.sources.showSources(guide.sources, ::openLink)
                        val expiry = guide.expires
                        if (expiry != null) {
                            val remaining = Duration.between(Instant.now(), expiry)
                            delay(remaining.toMillis())
                            binding.showMessage(R.string.posts_missing_guide)
                        }
                    } catch (_: IOException) {
                        binding.showMessage(R.string.posts_guide_error)
                        binding.retry.isVisible = true
                    }
                }
            }
        }
        return MaterialAlertDialogBuilder(requireContext())
            .setView(binding.root)
            .setPositiveButton(R.string.queue_close, null)
            .create()
    }

    // Format guide instructions
    private fun formatGuide(items: List<GuideItem>) = buildSpannedString {
        for ((index, item) in items.withIndex()) {
            if (index > 0) append("\n\n")
            val label = when (item.kind) {
                "myth" -> R.string.posts_myth
                "fact" -> R.string.posts_fact
                "do" -> R.string.posts_do
                "avoid" -> R.string.posts_avoid
                else -> null
            }
            if (label != null) {
                bold {
                    append(getString(label))
                    append('\n')
                }
            }
            append(item.instruction)
        }
    }

    // Display guide status
    private fun DialogPostGuideBinding.showMessage(message: Int) {
        title.isVisible = false
        retry.isVisible = false
        body.setText(message)
        sources.removeAllViews()
    }

    companion object {
        // Prepare guide dialog
        internal fun create(post: HealthPost): PostGuideDialog {
            val dialog = PostGuideDialog()
            val options = Bundle()
            options.putString("topic", post.topic)
            options.putString("guide", post.guideId)
            dialog.arguments = options
            return dialog
        }
    }
}
