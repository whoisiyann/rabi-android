package com.rabicheck.app.ui.towns

import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rabicheck.app.R
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.DialogTownPickerBinding
import com.rabicheck.app.di.townDirectoryFactory
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel
import kotlinx.coroutines.launch

private const val PICKER = "townPicker"
private const val SEARCH = "search"

// Connect saved town
internal fun Fragment.bindTownPicker(trigger: View, label: TextView, onOpen: () -> Unit = {}) {
    val preferences = TownPreferences(requireContext())
    val savedTown = preferences.selected
    label.text = if (savedTown == null) getString(R.string.location_region) else savedTown.name
    bindTownChoice(trigger, onOpen) { town ->
        preferences.selected = town
        label.text = if (town == null) getString(R.string.location_region) else town.name
    }
}

// Handle town selection
internal fun Fragment.bindTownChoice(trigger: View, onOpen: () -> Unit = {}, onChoice: (Town?) -> Unit) {
    childFragmentManager.setFragmentResultListener(PICKER, viewLifecycleOwner) { _, result ->
        val townId = result.getString("id")
        val town = if (townId == null) {
            null
        } else {
            val townName = result.getString("name").orEmpty()
            Town(townId, townName)
        }
        onChoice(town)
    }
    trigger.setOnClickListener {
        onOpen()
        if (childFragmentManager.findFragmentByTag(PICKER) == null) {
            TownPickerDialog().showNow(childFragmentManager, PICKER)
        }
    }
}

class TownPickerDialog : DialogFragment(R.layout.dialog_town_picker) {
    private val model by viewModels<TownDirectoryViewModel> { townDirectoryFactory() }
    private var searching = false

    // Choose dialog theme
    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    // Prepare town picker
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogTownPickerBinding.bind(view)
        val adapter = TownAdapter()
        searching = savedInstanceState?.getBoolean(SEARCH) == true
        with(binding) {
            backdrop.setOnClickListener { dismiss() }
            close.setOnClickListener { dismiss() }
            retry.setOnClickListener { model.retry() }
            towns.adapter = adapter
            towns.setOnItemClickListener { _, _, position, _ ->
                val town = adapter.getItem(position)
                val result = Bundle().apply {
                    putString("id", town?.id)
                    putString("name", town?.name)
                }
                parentFragmentManager.setFragmentResult(PICKER, result)
                dismiss()
            }
            openSearch.setOnClickListener {
                searching = true
                configureSearch()
                render(model.uiState.value, adapter)
                towns.setSelection(0)
            }
            query.doAfterTextChanged { text ->
                model.onQueryChanged(text.toString())
                towns.setSelection(0)
            }
            clear.setOnClickListener {
                query.text?.clear()
                showKeyboard()
            }
            ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
                applyInsets(insets)
                insets
            }
            configureSearch()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.uiState.collect { state -> binding.render(state, adapter) }
            }
        }
    }

    // Size picker window
    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        ViewCompat.requestApplyInsets(requireView())
    }

    // Save search mode
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SEARCH, searching)
    }

    // Adjust picker spacing
    private fun DialogTownPickerBinding.applyInsets(insets: WindowInsetsCompat) {
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        val keyboardHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val rootHeight = root.height
        val height = if (rootHeight > 0) rootHeight else resources.displayMetrics.heightPixels
        val gapRatio = if (searching) 0.111f else 0.133f
        val gap = (height * gapRatio).toInt()
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val sideMargin = (resources.displayMetrics.widthPixels - maxWidth) / 2
        val side = maxOf(bars.left, bars.right, sideMargin)
        val compact = resources.configuration.screenHeightDp < 480
        val top = if (compact) bars.top else maxOf(gap, bars.top)
        sheet.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            setMargins(side, top, side, keyboardHeight)
        }
        val bottomPadding = if (keyboardHeight > 0) {
            0
        } else {
            val minimum = resources.getDimensionPixelSize(R.dimen.picker_bottom)
            maxOf(bars.bottom, minimum)
        }
        sheet.updatePadding(bottom = bottomPadding)
    }

    // Switch search mode
    private fun DialogTownPickerBinding.configureSearch() {
        requireDialog().window?.setDimAmount(if (searching) 0.34f else 0.43f)
        subtitle.isVisible = !searching
        openSearch.isVisible = !searching
        search.isVisible = searching
        title.setText(if (searching) R.string.town_find else R.string.town_title)
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (searching) 21f else 22f)
        val headerHeight = if (searching) R.dimen.search_header_height else R.dimen.picker_header_height
        header.minimumHeight = resources.getDimensionPixelSize(headerHeight)
        towns.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            val gap = if (searching) R.dimen.search_gap else R.dimen.picker_gap
            topMargin = resources.getDimensionPixelSize(gap)
        }
        ViewCompat.requestApplyInsets(root)
        if (searching) showKeyboard()
    }

    // Show search keyboard
    private fun DialogTownPickerBinding.showKeyboard() {
        query.requestFocus()
        query.doOnLayout { field ->
            val window = requireDialog().window!!
            val keyboard = WindowCompat.getInsetsController(window, field)
            keyboard.show(WindowInsetsCompat.Type.ime())
        }
    }

    // Display town results
    private fun DialogTownPickerBinding.render(state: TownDirectoryUiState, adapter: TownAdapter) {
        val ready = state as? TownDirectoryUiState.Ready
        val items = ready?.towns.orEmpty()
        if (!searching && ready != null) {
            subtitle.text = resources.getQuantityString(R.plurals.town_count, items.size, items.size)
        }
        adapter.submit(items, searching)
        towns.updateLayoutParams<LinearLayout.LayoutParams> {
            height = if (items.isEmpty()) ViewGroup.LayoutParams.WRAP_CONTENT else 0
            weight = if (items.isEmpty()) 0f else 1f
        }
        feedback.isVisible = items.isEmpty()
        progress.isVisible = state == TownDirectoryUiState.Loading
        retry.isVisible = state == TownDirectoryUiState.Unavailable || state == TownDirectoryUiState.Empty
        val messageText = when (state) {
            TownDirectoryUiState.Loading -> R.string.town_loading
            TownDirectoryUiState.Unavailable -> R.string.town_unavailable
            TownDirectoryUiState.Empty -> R.string.town_empty
            is TownDirectoryUiState.Ready -> R.string.town_no_matches
        }
        message.setText(messageText)
    }
}
