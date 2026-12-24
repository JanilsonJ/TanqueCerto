package com.tanquecerto.app.ui.main

import android.content.ComponentName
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
import com.tanquecerto.app.ui.vehicle.backfillRoutes

/**
 * Hospeda as três abas. Os fragments são criados uma vez e alternados com show/hide, para cada
 * aba manter a rolagem e o estado.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val contentMotion = TabContentMotion()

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
        HeaderMenuHost(this) { binding.tabBar }
        onBackPressedDispatcher.addCallback(this, backToHome)
        keepBarAboveSystem()

        binding.tabBar.onSelect = ::showTab
        binding.tabBar.onReselect = { (fragmentOf(it) as TabScreen).scrollToTop() }
        removeStrayContent()
        showTab(Tab.named(savedInstanceState?.getString(KEY_TAB)))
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
        val compares = intent.getBooleanExtra(EXTRA_COMPARE, false)
        // O que está aberto é da aba que o abriu, e seguiria na frente dela mesmo oculta, ou da própria
        // tela, como o que se escolhe no menu.
        listOf(fragmentOf(binding.tabBar.selected).childFragmentManager, supportFragmentManager)
            .forEach { CompareSheet.dismissOpen(it, keepsThis = compares) }
        showTab(Tab.HOME)
        if (compares) CompareSheet.show(fragmentOf(Tab.HOME).childFragmentManager)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_TAB, binding.tabBar.selected.name)
        super.onSaveInstanceState(outState)
    }

    private fun showTab(tab: Tab) {
        binding.tabBar.select(tab)
        backToHome.isEnabled = tab != Tab.HOME
        val target = fragmentOf(tab)
        val others = Tab.entries.filterNot { it == tab }
            .mapNotNull { supportFragmentManager.findFragmentByTag(it.name) }
        contentMotion.run(leaving = others.firstOrNull { !it.isHidden }?.view) {
            val transaction = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
            others.forEach(transaction::hide)
            if (target.isAdded) transaction.show(target) else transaction.add(R.id.tabContent, target, tab.name)
            transaction.commitNow()
            target.view
        }
    }

    /**
     * O estado salvo por uma versão anterior pode trazer uma aba que não existe mais, que ficaria por
     * cima das outras, ou o número antigo do lugar do conteúdo, que muda entre versões e deixaria a
     * aba fora da tela. Gavetas não têm lugar no layout e ficam como estão.
     */
    private fun removeStrayContent() {
        val known = Tab.entries.map(Tab::name)
        val stray = supportFragmentManager.fragments.filter {
            it.id != NO_CONTAINER && (it.id != R.id.tabContent || it.tag !in known)
        }
        if (stray.isEmpty()) return
        val transaction = supportFragmentManager.beginTransaction()
        stray.forEach(transaction::remove)
        transaction.commitNow()
    }

    private fun fragmentOf(tab: Tab): Fragment =
        supportFragmentManager.findFragmentByTag(tab.name) ?: when (tab) {
            Tab.HOME -> HomeFragment()
            Tab.EXPENSES -> ExpensesFragment()
            Tab.GARAGE -> GarageFragment()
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

        /** O [Fragment.getId] de quem não está em um lugar do layout. */
        private const val NO_CONTAINER = 0

        private const val EXTRA_HOME = "home"
        private const val EXTRA_COMPARE = "compare"

        /**
         * Volta ao Início já aberto, de qualquer aba, e fecha o que está por cima dele; com o app
         * fechado, abre. É o intent do ícone: a tarefa que nasce dele é a mesma que o ícone traz de
         * volta, em vez de empilhar outra tela destas.
         */
        fun homeIntent(context: Context): Intent =
            Intent.makeMainActivity(ComponentName(context, MainActivity::class.java))
                .putExtra(EXTRA_HOME, true)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                )

        /** O mesmo que [homeIntent], já com os campos de preço. */
        fun compareIntent(context: Context): Intent = homeIntent(context).putExtra(EXTRA_COMPARE, true)
    }
}
