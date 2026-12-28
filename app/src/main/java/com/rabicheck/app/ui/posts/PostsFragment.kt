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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedPostId = savedInstanceState?.getString("openedPostId")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("openedPostId", openedPostId)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentPostsBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        bindHomeNavigation(binding.bottomNavigation, binding.postsList, R.id.health_posts)
        ViewCompat.setAccessibilityHeading(binding.postsHeading, true)
        binding.postsBack.setOnClickListener { returnToGuide() }
        val adapter = PostsAdapter(
            openGuide = { post ->
                if (post.topic == "ADVICE" || post.topic == "MYTHS") {
                    openedPostId = post.id
                    openGuideTopic(post.topic, post.guideId)
                } else if (isResumed && childFragmentManager.findFragmentByTag("guide") == null) {
                    PostGuideDialog.create(post).showNow(childFragmentManager, "guide")
                }
            },
            openLink = ::openLink,
            openAid = { openScreen(R.id.posts_first_aid) },
            load = {
                if (model.state.value.next != null) model.more()
                else model.refresh(postsLanguage(), restore = openedPostId != null)
            },
        )
        binding.postsList.itemAnimator = null
        binding.postsList.adapter = adapter
        val layout = binding.postsList.layoutManager as LinearLayoutManager
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // A browser can stop the activity. Revalidate the loaded pages before
                // returning to the same card, even if a newer post moved its position.
                val first = layout.findFirstVisibleItemPosition()
                val anchor = adapter.currentList.getOrNull(first) as? FeedRow.Card
                // A full-screen guide destroys the list view. Restore its source card by ID.
                val top = layout.findViewByPosition(first)?.top ?: binding.postsList.paddingTop
                var restoreId = anchor?.post?.id ?: openedPostId
                model.refresh(postsLanguage(), restore = restoreId != null)
                model.state.collect { state ->
                    adapter.render(state) {
                        val id = restoreId ?: return@render
                        if (!state.loading && !state.failed) {
                            val position = state.posts.indexOfFirst { it.id == id }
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
}
