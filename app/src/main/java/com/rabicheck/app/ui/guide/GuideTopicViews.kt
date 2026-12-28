package com.rabicheck.app.ui.guide

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.R
import com.rabicheck.app.data.model.GuideItem
import com.rabicheck.app.databinding.FragmentGuideTopicBinding
import com.rabicheck.app.databinding.ItemAdviceBinding
import com.rabicheck.app.databinding.ItemMythFactBinding
import com.rabicheck.app.databinding.ViewAdviceGroupBinding
import com.rabicheck.app.databinding.ViewTopicSourceBinding
import com.rabicheck.app.viewmodel.posts.ReaderState

internal fun FragmentGuideTopicBinding.renderTopic(
    topic: String,
    standalone: Boolean,
    state: ReaderState,
    openLink: (String) -> Unit,
) {
    cards.removeAllViews()
    sources.removeAllViews()
    if (state is ReaderState.Ready) {
        showItems(topic, state.guide.items)
        for (source in state.guide.sources) {
            val label = root.context.getString(R.string.topic_source, source.title)
            addSource(label, source.section) { openLink(source.url) }
        }
        return
    }

    topicStatus.isVisible = true
    topicChecker.setText(R.string.aid_heading)
    val loading = state == ReaderState.Loading
    topicRetry.isVisible = !loading
    topicPreview.isVisible = BuildConfig.DEBUG && standalone && !loading
    topicRetry.setText(if (state == ReaderState.Offline) R.string.town_retry else R.string.posts_refresh)
    topicMessage.setText(when {
        loading -> R.string.posts_loading_guide
        state == ReaderState.Offline -> R.string.posts_guide_error
        standalone -> R.string.topic_empty
        else -> R.string.posts_missing_guide
    })
}

internal fun FragmentGuideTopicBinding.showPreview(topic: String, openSource: () -> Unit) {
    if (!BuildConfig.DEBUG) return
    val resources = root.resources
    fun advice(array: Int, kind: String) = resources.getStringArray(array).toList().chunked(2)
        .map { (title, detail) -> GuideItem(kind, detail, title) }

    previewLabel.isVisible = true
    cards.removeAllViews()
    sources.removeAllViews()
    if (topic == "ADVICE") {
        showItems(topic, advice(R.array.preview_do, "do") + advice(R.array.preview_avoid, "avoid"))
        addSource(resources.getString(R.string.topic_preview_source), null, openSource)
    } else {
        val items = resources.getStringArray(R.array.preview_myths).mapIndexed { index, text ->
            GuideItem(if (index % 2 == 0) "myth" else "fact", text)
        }
        showItems(topic, items)
    }
}

private fun FragmentGuideTopicBinding.showItems(topic: String, items: List<GuideItem>) {
    topicStatus.isVisible = false
    if (BuildConfig.DEBUG) topicChecker.setText(R.string.topic_checker)
    val inflater = LayoutInflater.from(root.context)
    if (topic == "ADVICE") {
        for ((kind, group) in items.groupBy { it.kind }) {
            val positive = kind == "do"
            val section = ViewAdviceGroupBinding.inflate(inflater, cards, true)
            section.label.setText(if (positive) R.string.topic_do else R.string.topic_avoid)
            ViewCompat.setAccessibilityHeading(section.label, true)
            if (!positive) {
                val inset = root.resources.getDimensionPixelSize(R.dimen.topic_avoid_inset)
                section.rows.updatePadding(top = inset, bottom = inset)
            }
            group.forEach { section.rows.addAdvice(inflater, it, positive) }
        }
    } else {
        for ((claim, correction) in items.chunked(2)) {
            val card = ItemMythFactBinding.inflate(inflater, cards, true)
            card.claim.text = claim.instruction
            card.fact.text = correction.instruction
            ViewCompat.setScreenReaderFocusable(card.root, true)
        }
    }
}

private fun ViewGroup.addAdvice(inflater: LayoutInflater, item: GuideItem, positive: Boolean) {
    with(ItemAdviceBinding.inflate(inflater, this, true)) {
        val tile = if (positive) R.color.rabi_mint else R.color.rabi_butter
        val tint = if (positive) R.color.rabi_green else R.color.rabi_ochre
        icon.backgroundTintList = ColorStateList.valueOf(context.getColor(tile))
        icon.imageTintList = ColorStateList.valueOf(context.getColor(tint))
        icon.setImageResource(if (positive) R.drawable.ic_rabi_check_circle else R.drawable.ic_rabi_message)
        title.isVisible = item.title != null
        title.text = item.title
        detail.text = item.instruction
        ViewCompat.setScreenReaderFocusable(root, true)
    }
}

private fun FragmentGuideTopicBinding.addSource(label: String, section: String?, open: () -> Unit) {
    val row = ViewTopicSourceBinding.inflate(LayoutInflater.from(root.context), sources, true)
    row.sourceTitle.text = label
    row.root.contentDescription = root.context.getString(R.string.posts_link, label)
    row.root.tooltipText = section
    row.root.setOnClickListener { open() }
}
