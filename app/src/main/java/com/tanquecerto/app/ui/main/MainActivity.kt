package com.tanquecerto.app.ui.main

import android.content.Context
import android.content.Intent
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
import com.tanquecerto.app.ui.expenses.ExpensesFragment
import com.tanquecerto.app.ui.garage.GarageFragment
import com.tanquecerto.app.ui.home.CompareSheet
import com.tanquecerto.app.ui.home.HomeFragment
import com.tanquecerto.app.ui.settings.SettingsFragment
import com.tanquecerto.app.ui.vehicle.backfillRoutes

/**
 * Hospeda as quatro abas. Os fragments são criados uma vez e alternados com show/hide, para cada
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
        if (savedInstanceState == null) {
            backfillRoutes(applicationContext)
            openRequested(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequested(intent)
    }

    /** Reabrir pelos recentes traz o pedido antigo de volta: esse já foi atendido. */
    private fun openRequested(intent: Intent) {
        val replayed = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (replayed || !intent.getBooleanExtra(EXTRA_HOME, false)) return
        showTab(Tab.HOME)
        if (intent.getBooleanExtra(EXTRA_COMPARE, false)) CompareSheet.show(fragmentOf(Tab.HOME).childFragmentManager)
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
    }

    private fun fragmentOf(tab: Tab): Fragment =
        supportFragmentManager.findFragmentByTag(tab.name) ?: when (tab) {
            Tab.HOME -> HomeFragment()
            Tab.EXPENSES -> ExpensesFragment()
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

    companion object {
        private const val KEY_TAB = "tab"
        private const val EXTRA_HOME = "home"
        private const val EXTRA_COMPARE = "compare"

        /** Abre no Início, mesmo que o app esteja em outra aba. */
        fun homeIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).putExtra(EXTRA_HOME, true)

        /** Abre o Início já com os campos de preço. */
        fun compareIntent(context: Context): Intent = homeIntent(context).putExtra(EXTRA_COMPARE, true)
    }
}
