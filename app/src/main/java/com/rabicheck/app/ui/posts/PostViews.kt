package com.rabicheck.app.ui.posts

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.rabicheck.app.R
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.data.model.HealthSource
import com.rabicheck.app.databinding.ViewPostSourceBinding
import com.rabicheck.app.databinding.ViewPostTopicBinding

// Choose post language
internal fun Fragment.postsLanguage(): String {
    val language = resources.configuration.locales[0].language
    return if (language == "fil" || language == "tl") "fil" else "en"
}

private enum class Topic(
    @StringRes val label: Int,
    @StringRes val action: Int,
    @DrawableRes val icon: Int,
    @ColorRes val background: Int,
    @ColorRes val tint: Int,
) {
    MYTHS(R.string.home_topic, R.string.posts_read_myths, R.drawable.ic_rabi_message,
        R.color.rabi_butter, R.color.rabi_ochre),
    WOUND_CARE(R.string.posts_wound, R.string.posts_read_wound, R.drawable.ic_rabi_droplet,
        R.color.rabi_ice, R.color.rabi_blue),
    ADVICE(R.string.posts_advice, R.string.posts_read_advice, R.drawable.ic_rabi_check_circle,
        R.color.rabi_mint, R.color.rabi_green),
    PET_TIPS(R.string.posts_pet, R.string.posts_read_pet, 0, R.color.rabi_soft, R.color.rabi_brown),
    OTHER(R.string.posts_other, R.string.posts_read, R.drawable.ic_rabi_document,
        R.color.rabi_soft, R.color.rabi_brown),
}

// Display post topic
internal fun ViewPostTopicBinding.bindTopic(post: HealthPost, label: TextView, action: TextView? = null) {
    val matchingTopic = Topic.entries.firstOrNull { option -> option.name == post.topic }
    val topic = matchingTopic ?: Topic.OTHER
    label.setText(topic.label)
    action?.setText(topic.action)
    root.isVisible = true
    root.backgroundTintList = ColorStateList.valueOf(root.context.getColor(topic.background))
    postTitle.text = post.title
    calendar.isVisible = topic == Topic.PET_TIPS
    icon.isVisible = !calendar.isVisible
    icon.setImageResource(topic.icon)
    icon.imageTintList = ColorStateList.valueOf(root.context.getColor(topic.tint))
}

// Show source links
internal fun LinearLayout.showSources(sources: List<HealthSource>, openLink: (String) -> Unit) {
    val inflater = LayoutInflater.from(context)
    removeAllViews()
    for (source in sources) {
        val row = ViewPostSourceBinding.inflate(inflater, this, true)
        row.sourceTitle.text = source.title
        row.link.contentDescription = context.getString(R.string.posts_link, source.title)
        row.link.tooltipText = source.section
        row.link.setOnClickListener { openLink(source.url) }
    }
}
