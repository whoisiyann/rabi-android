package com.rabicheck.app.ui.posts

import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.rabicheck.app.R
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.databinding.FragmentPostsBinding
import com.rabicheck.app.ui.guide.openGuideTopic
import com.rabicheck.app.ui.home.bindHomeNavigation
import com.rabicheck.app.ui.home.returnToGuide
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openLink
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.posts.PostsViewModel
import kotlinx.coroutines.launch

class PostsFragment : Fragment(R.layout.fragment_posts) {
    private val model by activityViewModels<PostsViewModel>()
    private var openedPostId: String? = null

    // Restore selected post
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedPostId = savedInstanceState?.getString("openedPostId")
    }

    // Save selected post
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("openedPostId", openedPostId)
    }

    // Prepare posts screen
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentPostsBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        bindHomeNavigation(binding.bottomNavigation, binding.postsList, R.id.health_posts)
        ViewCompat.setAccessibilityHeading(binding.postsHeading, true)
        binding.postsBack.setOnClickListener { returnToGuide() }
        val adapter = PostsAdapter(
            openGuide = { post -> openPostGuide(post) },
            openLink = ::openLink,
            openAid = { openScreen(R.id.posts_first_aid) },
            load = { loadPosts() },
        )
        binding.postsList.itemAnimator = null
        binding.postsList.adapter = adapter
        val layout = binding.postsList.layoutManager as LinearLayoutManager
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Keep visible post
                val first = layout.findFirstVisibleItemPosition()
                val anchor = adapter.currentList.getOrNull(first) as? FeedRow.Card
                val firstView = layout.findViewByPosition(first)
                val top = if (firstView == null) binding.postsList.paddingTop else firstView.top

                // Restore post after guide
                var restoreId = if (anchor == null) openedPostId else anchor.post.id
                // Refresh after browser visit
                model.refresh(postsLanguage(), restore = restoreId != null)
                model.state.collect { state ->
                    adapter.render(state) {
                        val id = restoreId ?: return@render
                        if (!state.loading && !state.failed) {
                            val position = state.posts.indexOfFirst { post -> post.id == id }
                            if (position >= 0) {
                                layout.scrollToPositionWithOffset(position, top - binding.postsList.paddingTop)
                            }
                            restoreId = null
                            openedPostId = null
                        }
                    }
                }
            }
        }
    }

    // Open linked guide
    private fun openPostGuide(post: HealthPost) {
        if (post.topic == "ADVICE" || post.topic == "MYTHS") {
            openedPostId = post.id
            openGuideTopic(post.topic, post.guideId)
        } else if (isResumed && childFragmentManager.findFragmentByTag("guide") == null) {
            val dialog = PostGuideDialog.create(post)
            dialog.showNow(childFragmentManager, "guide")
        }
    }

    // Load more or refresh
    private fun loadPosts() {
        if (model.state.value.next != null) {
            model.more()
        } else {
            model.refresh(postsLanguage(), restore = openedPostId != null)
        }
    }
}
