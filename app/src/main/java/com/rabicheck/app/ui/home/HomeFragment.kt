package com.rabicheck.app.ui.home

import android.os.Bundle
import android.view.View
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentHomeBinding
import com.rabicheck.app.ui.checker.openBiteChecker
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.ui.posts.bindTopic
import com.rabicheck.app.ui.posts.postsLanguage
import com.rabicheck.app.ui.towns.bindTownPicker
import com.rabicheck.app.viewmodel.home.Greeting
import com.rabicheck.app.viewmodel.home.HomeViewModel
import com.rabicheck.app.viewmodel.posts.PostsViewModel
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val model by viewModels<HomeViewModel>()
    private val posts by activityViewModels<PostsViewModel>()

    // Prepare home screen
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentHomeBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        bindHomeNavigation(binding.bottomNavigation, binding.content, R.id.home)
        val windowController = WindowCompat.getInsetsController(requireActivity().window, view)
        windowController.show(WindowInsetsCompat.Type.systemBars())
        binding.cards.firstAid.setOnClickListener { openScreen(R.id.aid) }
        if (BuildConfig.DEBUG) {
            binding.cards.startCheck.isEnabled = true
            binding.cards.startCheck.setOnClickListener { openBiteChecker() }
        }
        binding.cards.officeCard.setOnClickListener { openScreen(R.id.health_posts) }
        binding.header.town.clipToOutline = true
        bindTownPicker(binding.header.town, binding.header.townName)

        val locale = resources.configuration.locales[0]
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d", locale)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.refresh()
                launch {
                    posts.refresh(postsLanguage())
                    posts.state.collect { state ->
                        val featured = state.posts.firstOrNull()
                        with(binding.cards) {
                            officeBanner.root.isVisible = featured != null
                            if (featured == null) {
                                officeTopic.setText(R.string.guide_posts_detail)
                            } else {
                                officeBanner.bindTopic(featured, officeTopic)
                            }
                        }
                    }
                }
                model.uiState.collect { state ->
                    val date = dateFormat.format(state.date)
                    binding.header.today.text = date.uppercase(locale)
                    val greeting = when (state.greeting) {
                        Greeting.MORNING -> R.string.home_morning
                        Greeting.AFTERNOON -> R.string.home_afternoon
                        Greeting.EVENING -> R.string.home_evening
                    }
                    binding.header.greeting.setText(greeting)
                }
            }
        }
    }
}
