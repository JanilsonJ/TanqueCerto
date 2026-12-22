package com.tanquecerto.app.ui.main

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ActivityMainBinding
import com.tanquecerto.app.ui.garage.GarageFragment
import com.tanquecerto.app.ui.home.HomeFragment
import com.tanquecerto.app.ui.settings.SettingsFragment

/**
 * Hospeda as três abas. Os fragments são criados uma vez e alternados com show/hide, para cada
 * aba manter a rolagem e o estado.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    private val backToHome = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = showTab(Tab.HOME)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // O tema de abertura só vale até a primeira tela existir.
        setTheme(R.style.Theme_TanqueCerto)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        onBackPressedDispatcher.addCallback(this, backToHome)
        keepBarAboveSystem()

        val saved = savedInstanceState?.getString(KEY_TAB)?.let(Tab::valueOf) ?: Tab.HOME
        binding.tabBar.onSelect = ::showTab
        binding.tabBar.onReselect = { (fragmentOf(it) as TabScreen).scrollToTop() }
        showTab(saved)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_TAB, binding.tabBar.selected.name)
        super.onSaveInstanceState(outState)
    }

    private fun showTab(tab: Tab) {
        binding.tabBar.select(tab, animate = true)
        backToHome.isEnabled = tab != Tab.HOME
        val target = fragmentOf(tab)
        val transaction = supportFragmentManager.beginTransaction()
            .setReorderingAllowed(true)
            .setCustomAnimations(R.animator.tab_fade_in, R.animator.tab_fade_out)
        Tab.entries.filterNot { it == tab }
            .mapNotNull { supportFragmentManager.findFragmentByTag(it.name) }
            .forEach(transaction::hide)
        if (target.isAdded) transaction.show(target) else transaction.add(R.id.tabContent, target, tab.name)
        transaction.commitNow()
        matchBarsTo(target as TabScreen)
    }

    /** Numa aba escura o degradê claro e os ícones escuros das barras ficariam errados. */
    private fun matchBarsTo(screen: TabScreen) {
        val darkIcons = !screen.isAlwaysDark && resources.getBoolean(R.bool.light_system_bars)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
        binding.tabFade.isVisible = !screen.isAlwaysDark
    }

    private fun fragmentOf(tab: Tab): Fragment =
        supportFragmentManager.findFragmentByTag(tab.name) ?: when (tab) {
            Tab.HOME -> HomeFragment()
            Tab.GARAGE -> GarageFragment()
            Tab.SETTINGS -> SettingsFragment()
        }

    /** A barra fica acima dos gestos ou dos três botões e some com o teclado. */
    private fun keepBarAboveSystem() {
        val margin = resources.getDimensionPixelSize(R.dimen.tab_bar_margin)
        ViewCompat.setOnApplyWindowInsetsListener(binding.tabBarArea) { area, insets ->
            val edges = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            area.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())
            binding.tabBar.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = margin + edges.left
                rightMargin = margin + edges.right
                bottomMargin = margin + edges.bottom
            }
            insets
        }
    }

    private companion object {
        const val KEY_TAB = "tab"
    }
}
