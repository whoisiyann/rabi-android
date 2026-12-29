package com.rabicheck.app.ui.home

import android.content.res.ColorStateList
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class QuickActionsDialog : DialogFragment(R.layout.dialog_quick_actions) {
    private val model by viewModels<QuickActionsViewModel>()

    // Choose dialog theme
    override fun getTheme() = R.style.Theme_Rabi_QuickOverlay

    // Size dialog window
    override fun onStart() {
        super.onStart()
        val window = requireDialog().window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.requestApplyInsets(requireView())
    }

    // Connect quick actions
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogQuickActionsBinding.bind(view)
        if (savedInstanceState == null && arguments?.getBoolean("openEmergency") == true) {
            model.openEmergency()
        }
        if (savedInstanceState == null && arguments?.getBoolean("startCountdown") == true) {
            model.startTimer(SystemClock.elapsedRealtime())
        }
        with(binding) {
            menuPanel.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
            ViewCompat.setAccessibilityHeading(helpTitle, true)
            ViewCompat.setOnApplyWindowInsetsListener(helpPanel) { panel, insets ->
                val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                val bars = insets.getInsets(edges)
                val vertical = maxOf(bars.top, bars.bottom)
                panel.updatePadding(bars.left, vertical, bars.right, vertical)
                insets
            }
            backdrop.setOnClickListener { dismiss() }
            closeMenu.setOnClickListener { dismiss() }
            ask.bind(R.string.quick_ask, R.string.quick_ask_detail, Icon.ASK) { openScreen(R.id.ask_rabi) }
            wash.bind(R.string.quick_timer, R.string.quick_timer_detail, Icon.WASH) { model.openWash() }
            emergency.bind(R.string.quick_emergency, R.string.quick_emergency_detail, Icon.PHONE) {
                model.openEmergency()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.panel.collectLatest { panel ->
                    binding.showPanel(panel)
                    if (panel == QuickPanel.COUNTDOWN) binding.showCountdown()
                }
            }
        }
    }

    // Show remaining wash time
    private suspend fun DialogQuickActionsBinding.showCountdown() {
        val locale = resources.configuration.locales[0]
        val spokenTime = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE)
        val timer = model.countdownSeconds(SystemClock::elapsedRealtime)
        timer.collect { remaining ->
            val minutes = remaining / 60
            val seconds = remaining % 60
            countdown.text = getString(R.string.wash_time, minutes, seconds)
            countdown.contentDescription = spokenTime.formatMeasures(
                Measure(minutes, MeasureUnit.MINUTE),
                Measure(seconds, MeasureUnit.SECOND),
            )
        }
    }

    // Show selected panel
    private fun DialogQuickActionsBinding.showPanel(panel: QuickPanel) {
        val menu = panel == QuickPanel.MENU
        val background = if (menu) R.color.quick_scrim else R.color.help_scrim
        root.setBackgroundColor(requireContext().getColor(background))
        menuPanel.isVisible = menu
        helpPanel.isVisible = !menu
        countdown.isVisible = panel == QuickPanel.COUNTDOWN
        countdown.keepScreenOn = panel == QuickPanel.COUNTDOWN
        helpCard.setBackgroundResource(
            if (panel == QuickPanel.EMERGENCY) R.drawable.bg_answer else R.drawable.bg_wash_timer,
        )
        helpAction.setOnClickListener {
            if (panel == QuickPanel.WASH) model.startTimer(SystemClock.elapsedRealtime())
            else dismiss()
        }
        when (panel) {
            QuickPanel.MENU -> ViewCompat.setAccessibilityPaneTitle(menuPanel, getString(R.string.quick_title))
            QuickPanel.EMERGENCY -> showHelp(Icon.PHONE, R.string.quick_emergency, R.string.emergency_body)
            QuickPanel.WASH -> showHelp(Icon.WASH, R.string.wash_title, R.string.wash_body, R.string.wash_start)
            QuickPanel.COUNTDOWN -> showHelp(Icon.WASH, R.string.wash_running, R.string.wash_reminder, R.string.wash_stop)
            QuickPanel.FINISHED -> showHelp(Icon.WASH, R.string.wash_finished, R.string.wash_next)
        }
        val target = if (menu) menuPanel else helpPanel
        ViewCompat.requestApplyInsets(target)
        if (menu || panel == QuickPanel.EMERGENCY) {
            target.alpha = 0f
            target.animate().alpha(1f).setDuration(180).start()
        }
    }

    // Show help details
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

    // Prepare action button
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

        // Apply icon colors
        fun applyTo(view: ImageView) {
            view.setImageResource(image)
            view.backgroundTintList = ColorStateList.valueOf(view.context.getColor(fill))
            view.imageTintList = ColorStateList.valueOf(view.context.getColor(tint))
        }
    }
}
