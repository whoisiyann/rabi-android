package com.rabicheck.app.ui.centers

import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogCenterSearchBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import kotlinx.coroutines.launch

class CenterSearchDialog : DialogFragment(R.layout.dialog_center_search) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogCenterSearchBinding.bind(view)
        binding.sheet.revealClinic()
        binding.sheetHeading.title.setText(R.string.search_centers)
        ViewCompat.setAccessibilityHeading(binding.sheetHeading.title, true)
        // Outside tap dismissal
        binding.root.setOnClickListener { dismiss() }
        binding.sheetHeading.close.setOnClickListener { dismiss() }
        binding.showResults.setOnClickListener { dismiss() }
        binding.bindQuery()
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            binding.applyInsets(insets)
            insets
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state -> binding.render(state) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        window.setDimAmount(0.45f)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        requireView().doOnLayout { ViewCompat.requestApplyInsets(it) }
    }

    // Keyboard safe actions
    private fun DialogCenterSearchBinding.applyInsets(insets: WindowInsetsCompat) {
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val side = maxOf(bars.left, bars.right, (root.width - maxWidth) / 2)
        // Figma backdrop ratio
        val gap = root.height * 74 / 874
        root.updatePadding(left = side, top = maxOf(gap, bars.top), right = side, bottom = keyboard)
        val minimum = resources.getDimensionPixelSize(R.dimen.picker_bottom)
        sheet.updatePadding(bottom = if (keyboard > 0) 0 else maxOf(bars.bottom, minimum))
    }

    // Shared directory query
    private fun DialogCenterSearchBinding.bindQuery() {
        val config = resources.configuration
        if (config.screenWidthDp < 360 || config.fontScale > 1.3f) {
            val padding = (6 * resources.displayMetrics.density).toInt()
            searchBar.updatePadding(left = padding, right = padding)
        }
        query.setText(model.state.value.query)
        query.setSelection(query.length())
        query.doAfterTextChanged { model.search(it.toString()) }
        query.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) dismiss()
            action == EditorInfo.IME_ACTION_SEARCH
        }
        clear.setOnClickListener {
            query.text?.clear()
            showKeyboard()
        }
        showKeyboard()
    }

    private fun DialogCenterSearchBinding.showKeyboard() {
        query.requestFocus()
        query.doOnLayout {
            val window = requireNotNull(requireDialog().window)
            WindowCompat.getInsetsController(window, query).show(WindowInsetsCompat.Type.ime())
        }
    }

    private fun DialogCenterSearchBinding.render(state: CenterListState) {
        if (query.text.toString() != state.query) query.setText(state.query)
        val matches = state.rows.isNotEmpty() && !state.failed && !state.loading
        searchPanel.minimumHeight = if (matches) 0 else (250 * resources.displayMetrics.density).toInt()
        searchIcon.isVisible = !matches
        searchDetail.isVisible = !state.loading && !matches
        searchStatus.textSize = if (matches) 14f else 19f
        results.removeAllViews()
        when {
            state.loading -> searchStatus.setText(R.string.center_loading)
            state.stale -> showMessage(R.string.center_stale, R.string.center_stale_body)
            state.failed -> showMessage(R.string.center_unavailable, R.string.center_offline_body)
            state.noMatches -> showMessage(R.string.search_no_matches, R.string.search_try_again)
            state.rows.isEmpty() -> showMessage(R.string.center_empty, R.string.center_empty_body)
            else -> showMatches(state)
        }

        searchAction.isVisible = !state.loading && (state.failed || state.rows.isEmpty())
        // Stale hours retry
        if (state.noMatches && !state.failed) {
            searchAction.setText(R.string.search_clear_filters)
            searchAction.setOnClickListener {
                model.clear()
                content.scrollTo(0, 0)
                showKeyboard()
            }
        } else {
            searchAction.setText(R.string.town_retry)
            searchAction.setOnClickListener { model.refresh() }
        }
    }

    private fun DialogCenterSearchBinding.showMessage(@StringRes title: Int, @StringRes detail: Int) {
        searchStatus.setText(title)
        searchDetail.setText(detail)
    }

    // Clinic match preview
    private fun DialogCenterSearchBinding.showMatches(state: CenterListState) {
        val count = state.rows.size
        searchStatus.text = resources.getQuantityString(R.plurals.search_matches, count, count)
        searchDetail.setText(R.string.search_tap)
        val padding = (12 * resources.displayMetrics.density).toInt()
        for (row in state.rows) {
            val center = row.center
            val item = TextView(requireContext())
            item.setTextAppearance(R.style.Widget_Rabi_OnboardingText_Strong)
            val place = center.address.ifBlank { center.town.name }
            val pin = if (center.point == null) " · " + getString(R.string.clinic_no_pin) else ""
            item.text = android.text.SpannableStringBuilder(center.name).apply {
                val start = length
                append("\n").append(place).append(pin)
                setSpan(android.text.style.RelativeSizeSpan(0.86f), start, length, 0)
                val color = requireContext().getColor(R.color.rabi_sub)
                setSpan(android.text.style.ForegroundColorSpan(color), start, length, 0)
            }
            item.setTextColor(requireContext().getColor(R.color.rabi_ink))
            item.minimumHeight = 4 * padding
            item.gravity = Gravity.CENTER_VERTICAL
            item.setPadding(padding, padding, padding, padding)
            item.isFocusable = true
            item.setOnClickListener {
                val screen = requireParentFragment() as CenterListFragment
                dismiss()
                screen.showResult(center.id)
            }
            results.addView(item)
        }
    }
}
