package com.rabicheck.app.ui.home

import android.os.Bundle
import android.view.View
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentHomeBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.ui.towns.bindTownPicker
import com.rabicheck.app.viewmodel.home.Greeting
import com.rabicheck.app.viewmodel.home.HomeViewModel
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val model by viewModels<HomeViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentHomeBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        binding.bottomNavigation.root.attachTo(binding.content)
        binding.bottomNavigation.quickActions.setOnClickListener { openScreen(R.id.quick_menu) }
        WindowCompat.getInsetsController(requireActivity().window, view)
            .show(WindowInsetsCompat.Type.systemBars())
        binding.cards.firstAid.setOnClickListener { openScreen(R.id.aid) }
        binding.header.town.clipToOutline = true
        bindTownPicker(binding.header.town, binding.header.townName)

        val locale = resources.configuration.locales[0]
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d", locale)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.refresh()
                model.uiState.collect { state ->
                    binding.header.today.text = dateFormat.format(state.date).uppercase(locale)
                    binding.header.greeting.setText(
                        when (state.greeting) {
                            Greeting.MORNING -> R.string.home_morning
                            Greeting.AFTERNOON -> R.string.home_afternoon
                            Greeting.EVENING -> R.string.home_evening
                        },
                    )
                }
            }
        }
    }
}
