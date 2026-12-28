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

internal fun Fragment.bindTownPicker(trigger: View, label: TextView, onOpen: () -> Unit = {}) {
    val preferences = TownPreferences(requireContext())
    label.text = preferences.selected?.name ?: getString(R.string.location_region)
    bindTownChoice(trigger, onOpen) { town ->
        preferences.selected = town
        label.text = town?.name ?: getString(R.string.location_region)
    }
}

internal fun Fragment.bindTownChoice(trigger: View, onOpen: () -> Unit = {}, onChoice: (Town?) -> Unit) {
    childFragmentManager.setFragmentResultListener(PICKER, viewLifecycleOwner) { _, result ->
        val town = result.getString("id")?.let { Town(it, result.getString("name").orEmpty()) }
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

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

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
            query.doAfterTextChanged {
                model.onQueryChanged(it.toString())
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
                model.uiState.collect { binding.render(it, adapter) }
            }
        }
    }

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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SEARCH, searching)
    }

    private fun DialogTownPickerBinding.applyInsets(insets: WindowInsetsCompat) {
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val height = root.height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val gap = (height * if (searching) 0.111f else 0.133f).toInt()
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val side = maxOf(bars.left, bars.right, (resources.displayMetrics.widthPixels - maxWidth) / 2)
        val compact = resources.configuration.screenHeightDp < 480
        sheet.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            setMargins(side, if (compact) bars.top else maxOf(gap, bars.top), side, ime)
        }
        sheet.updatePadding(bottom = if (ime > 0) 0 else maxOf(bars.bottom, resources.getDimensionPixelSize(R.dimen.picker_bottom)))
    }

    private fun DialogTownPickerBinding.configureSearch() {
        requireDialog().window?.setDimAmount(if (searching) 0.34f else 0.43f)
        subtitle.isVisible = !searching
        openSearch.isVisible = !searching
        search.isVisible = searching
        title.setText(if (searching) R.string.town_find else R.string.town_title)
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (searching) 21f else 22f)
        header.minimumHeight = resources.getDimensionPixelSize(
            if (searching) R.dimen.search_header_height else R.dimen.picker_header_height,
        )
        towns.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            topMargin = resources.getDimensionPixelSize(if (searching) R.dimen.search_gap else R.dimen.picker_gap)
        }
        ViewCompat.requestApplyInsets(root)
        if (searching) showKeyboard()
    }

    private fun DialogTownPickerBinding.showKeyboard() {
        query.requestFocus()
        query.doOnLayout {
            WindowCompat.getInsetsController(requireDialog().window!!, it).show(WindowInsetsCompat.Type.ime())
        }
    }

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
        message.setText(
            when (state) {
                TownDirectoryUiState.Loading -> R.string.town_loading
                TownDirectoryUiState.Unavailable -> R.string.town_unavailable
                TownDirectoryUiState.Empty -> R.string.town_empty
                is TownDirectoryUiState.Ready -> R.string.town_no_matches
            },
        )
    }
}
