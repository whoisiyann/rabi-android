package com.rabicheck.app.ui.home

import android.content.res.ColorStateList
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogQuickActionsBinding
import com.rabicheck.app.databinding.ViewQuickActionBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.home.QuickActionsViewModel
import com.rabicheck.app.viewmodel.home.QuickPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class QuickActionsDialog : DialogFragment(R.layout.dialog_quick_actions) {
    private val model by viewModels<QuickActionsViewModel>()

    override fun getTheme() = R.style.Theme_Rabi_QuickOverlay

    override fun onStart() {
        super.onStart()
        requireDialog().window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.requestApplyInsets(requireView())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogQuickActionsBinding.bind(view)
        if (savedInstanceState == null && arguments?.getBoolean("startCountdown") == true) {
            model.startTimer(SystemClock.elapsedRealtime())
        }
        with(binding) {
            menuPanel.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
            ViewCompat.setOnApplyWindowInsetsListener(helpPanel) { panel, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                panel.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
            backdrop.setOnClickListener { dismiss() }
            closeMenu.setOnClickListener { dismiss() }
            ask.bind(R.string.quick_ask, R.string.quick_ask_detail, Icon.ASK) { openScreen(R.id.ask_rabi) }
            wash.bind(R.string.quick_timer, R.string.quick_timer_detail, Icon.WASH) { model.openWash() }
            emergency.bind(R.string.quick_emergency, R.string.quick_emergency_detail, Icon.PHONE) {
                model.openEmergency()
            }
            helpAction.setOnClickListener {
                if (model.panel.value == QuickPanel.WASH) model.startTimer(SystemClock.elapsedRealtime())
                else dismiss()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.panel.collectLatest { panel ->
                    binding.showPanel(panel)
                    if (panel == QuickPanel.COUNTDOWN) binding.updateCountdown()
                }
            }
        }
    }

    private fun DialogQuickActionsBinding.showPanel(panel: QuickPanel) {
        val menu = panel == QuickPanel.MENU
        root.setBackgroundColor(requireContext().getColor(if (menu) R.color.quick_scrim else R.color.help_scrim))
        menuPanel.isVisible = menu
        helpPanel.isVisible = !menu
        countdown.isVisible = panel == QuickPanel.COUNTDOWN
        when (panel) {
            QuickPanel.MENU -> ViewCompat.setAccessibilityPaneTitle(menuPanel, getString(R.string.quick_title))
            QuickPanel.EMERGENCY -> showHelp(Icon.PHONE, R.string.quick_emergency, R.string.emergency_body)
            QuickPanel.WASH -> showHelp(Icon.WASH, R.string.wash_title, R.string.wash_body, R.string.wash_start)
            QuickPanel.COUNTDOWN -> showHelp(Icon.WASH, R.string.wash_running, R.string.wash_reminder, R.string.wash_stop)
            QuickPanel.FINISHED -> showHelp(Icon.WASH, R.string.wash_finished, R.string.aid_care_text)
        }
        val target = if (menu) menuPanel else helpPanel
        ViewCompat.requestApplyInsets(target)
        target.alpha = 0f
        target.animate().alpha(1f).setDuration(180).start()
    }

    private fun DialogQuickActionsBinding.showHelp(
        icon: Icon,
        @StringRes title: Int,
        @StringRes body: Int,
        @StringRes action: Int = R.string.queue_close,
    ) {
        icon.applyTo(helpIcon)
        helpTitle.setText(title)
        helpText.setText(body)
        helpAction.setText(action)
        ViewCompat.setAccessibilityPaneTitle(helpPanel, getString(title))
        helpCard.scrollTo(0, 0)
    }

    private suspend fun DialogQuickActionsBinding.updateCountdown() {
        while (true) {
            val remaining = model.remainingMs(SystemClock.elapsedRealtime())
            if (remaining == 0L) return
            val seconds = (remaining + 999) / 1000
            countdown.text = getString(R.string.wash_time, seconds / 60, seconds % 60)
            delay((remaining - 1) % 1000 + 1)
        }
    }

    private fun ViewQuickActionBinding.bind(
        @StringRes label: Int,
        @StringRes detail: Int,
        tile: Icon,
        onClick: () -> Unit,
    ) {
        tile.applyTo(icon)
        title.setText(label)
        description.setText(detail)
        root.setOnClickListener { onClick() }
    }

    private enum class Icon(@DrawableRes val image: Int, @ColorRes val fill: Int, @ColorRes val tint: Int) {
        ASK(R.drawable.ic_rabi_message, R.color.rabi_soft, R.color.rabi_brown),
        WASH(R.drawable.ic_rabi_droplet, R.color.rabi_ice, R.color.rabi_blue),
        PHONE(R.drawable.ic_rabi_phone, R.color.rabi_butter, R.color.rabi_ochre);

        fun applyTo(view: ImageView) {
            view.setImageResource(image)
            view.backgroundTintList = ColorStateList.valueOf(view.context.getColor(fill))
            view.imageTintList = ColorStateList.valueOf(view.context.getColor(tint))
        }
    }
}
