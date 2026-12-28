package com.rabicheck.app.ui.checker

import androidx.fragment.app.Fragment
import com.rabicheck.app.R
import com.rabicheck.app.ui.onboarding.openScreen

// Only Guide offers this entry in release, where it always opens first aid.
internal fun Fragment.openBiteChecker() = openScreen(R.id.topic_first_aid)
