package com.tanquecerto.app.ui.settings

import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.ScrollView
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets

/** Base das abas ainda no tema antigo, até serem redesenhadas. */
abstract class LegacyTabFragment : Fragment(), TabScreen {
    final override val isAlwaysDark: Boolean get() = true

    protected abstract val scroll: ScrollView?

    final override fun onGetLayoutInflater(savedInstanceState: Bundle?): LayoutInflater =
        super.onGetLayoutInflater(savedInstanceState)
            .cloneInContext(ContextThemeWrapper(requireContext(), R.style.Theme_TanqueCerto_Legacy))

    private var memory: ScrollMemory? = null

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        memory = ScrollMemory(requireNotNull(scroll), savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        memory?.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        memory = null
        super.onDestroyView()
    }

    protected fun setUpScreen(root: View, title: View) {
        root.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        requireNotNull(scroll).applyTabInsets(top = false)
        ViewCompat.setAccessibilityHeading(title, true)
    }

    final override fun scrollToTop() {
        scroll?.smoothScrollTo(0, 0)
    }
}
