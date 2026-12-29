package com.rabicheck.app.ui.posts

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rabicheck.app.R
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.databinding.ItemHealthPostBinding
import com.rabicheck.app.databinding.ItemPostsStatusBinding
import com.rabicheck.app.viewmodel.posts.PostsState

internal sealed interface FeedRow {
    data class Card(val post: HealthPost) : FeedRow
    data class Status(val empty: Boolean, val loading: Boolean, val failed: Boolean, val more: Boolean) : FeedRow
}

internal class PostsAdapter(
    private val openGuide: (HealthPost) -> Unit,
    private val openLink: (String) -> Unit,
    private val openAid: () -> Unit,
    private val load: () -> Unit,
) : ListAdapter<FeedRow, RecyclerView.ViewHolder>(Diff) {
    // Update post list
    fun render(state: PostsState, onCommitted: () -> Unit) {
        val rows = buildList<FeedRow> {
            for (post in state.posts) {
                add(FeedRow.Card(post))
            }
            val empty = state.posts.isEmpty()
            val more = state.next != null
            if (empty || more) {
                add(FeedRow.Status(empty, state.loading, state.failed, more))
            }
        }
        submitList(rows, onCommitted)
    }

    // Choose row layout
    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is FeedRow.Card -> R.layout.item_health_post
        is FeedRow.Status -> R.layout.item_posts_status
    }

    // Create list row
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == R.layout.item_health_post) {
            CardHolder(ItemHealthPostBinding.inflate(inflater, parent, false))
        } else StatusHolder(ItemPostsStatusBinding.inflate(inflater, parent, false))
    }

    // Display row content
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is FeedRow.Card -> with((holder as CardHolder).binding) {
                banner.bindTopic(row.post, topic, readGuide)
                ViewCompat.setAccessibilityHeading(banner.postTitle, true)
                body.text = row.post.text
                readGuide.setOnClickListener { openGuide(row.post) }
                sources.showSources(row.post.sources, openLink)
            }
            is FeedRow.Status -> with((holder as StatusHolder).binding) {
                shield.isVisible = row.empty
                postsAid.isVisible = row.empty
                postsAid.setOnClickListener { openAid() }
                message.isVisible = row.loading || row.failed || !row.more
                val messageText = when {
                    row.loading -> R.string.posts_loading
                    row.failed -> R.string.posts_error
                    else -> R.string.guide_no_posts
                }
                message.setText(messageText)
                action.isVisible = !row.loading
                val buttonLabel = when {
                    row.failed -> R.string.town_retry
                    row.more -> R.string.posts_more
                    else -> R.string.posts_refresh
                }
                action.setText(buttonLabel)
                action.setOnClickListener { load() }
            }
        }
    }

    private class CardHolder(val binding: ItemHealthPostBinding) : RecyclerView.ViewHolder(binding.root)
    private class StatusHolder(val binding: ItemPostsStatusBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<FeedRow>() {
        // Compare post IDs
        override fun areItemsTheSame(oldItem: FeedRow, newItem: FeedRow) =
            if (oldItem is FeedRow.Card && newItem is FeedRow.Card) oldItem.post.id == newItem.post.id
            else oldItem is FeedRow.Status && newItem is FeedRow.Status

        // Compare row contents
        override fun areContentsTheSame(oldItem: FeedRow, newItem: FeedRow) = oldItem == newItem
    }
}
