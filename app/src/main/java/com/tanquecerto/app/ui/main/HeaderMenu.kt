package com.tanquecerto.app.ui.main

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePaddingRelative
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.backup.BackupExporter
import com.tanquecerto.app.databinding.HeaderMenuBinding
import com.tanquecerto.app.overlay.takeAccessibilityFocus
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.settings.bindTheme
import com.tanquecerto.app.ui.settings.onWidgetSwitch
import com.tanquecerto.app.ui.settings.renderWidgetSwitch

/**
 * Menu do botão do cabeçalho. É filho da aba que o abriu, para reencontrar o botão ao ser recriado. O
 * que se escolhe volta em [RESULT] com o menu já fora da vista, e quem abre o destino é o
 * [HeaderMenuHost]; só o tema muda aqui, com o menu aberto.
 */
class HeaderMenu : DialogFragment() {
    private var binding: HeaderMenuBinding? = null
    private var rendered: HeaderMenuState? = null
    private val subscriptions = mutableListOf<Subscription>()

    private val settings by lazy { SettingsStore.from(requireContext()) }
    private val exporter by lazy { BackupExporter.from(requireContext()) }

    override fun getTheme(): Int = R.style.ThemeOverlay_TanqueCerto_HeaderMenu

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = ComponentDialog(requireContext(), theme)
        WindowCompat.setDecorFitsSystemWindows(requireNotNull(dialog.window), false)
        dialog.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = close()
        })
        return dialog
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        HeaderMenuBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        views.menuRoot.anchor = requireParentFragment().requireView().findViewById(R.id.headerAction)
        views.menuRoot.applySystemInsets(drawUnderBars = false)
        ViewCompat.setAccessibilityPaneTitle(views.menuCard, getString(R.string.menu_title))
        setUpItems(views)
        render()
        // Recriado, ao girar ou mudar o tema, o menu já estava aberto.
        if (savedInstanceState == null) animateIn(views)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += settings.observe(::render)
        subscriptions += AccessibilityAccess.observe(requireContext(), ::render)
        subscriptions += exporter.observe(::render)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroyView() {
        // Cancelar não chama o fim da saída: recriado no meio dela, o menu volta aberto.
        binding?.root?.animate()?.cancel()
        binding = null
        rendered = null
        super.onDestroyView()
    }

    private fun setUpItems(views: HeaderMenuBinding) {
        views.menuRoot.setOnClickListener { close() }
        val side = resources.getDimensionPixelSize(R.dimen.menu_row_padding)
        views.menuWidget.updatePaddingRelative(start = side, end = side)
        views.menuWidget.onWidgetSwitch { wantsOn ->
            close(if (wantsOn) HeaderMenuAction.TURN_WIDGET_ON else HeaderMenuAction.TURN_WIDGET_OFF)
        }
        views.menuTheme.bindTheme(settings)
        views.menuApps.setIcon(R.drawable.ic_apps)
        views.menuApps.label = getString(R.string.apps_title)
        views.menuApps.setOnClickListener { close(HeaderMenuAction.CHOOSE_APPS) }
        views.menuExport.setIcon(R.drawable.ic_export)
        views.menuExport.setOnClickListener { close(HeaderMenuAction.EXPORT_BACKUP) }
        views.menuSettings.setOnClickListener { close(HeaderMenuAction.OPEN_SETTINGS) }
    }

    private fun render() {
        val views = binding ?: return
        val state = headerMenuState(AccessibilityAccess.status(requireContext()), settings.theme, exporter.state)
        // Sem mudança, nada é reescrito: o foco do leitor de tela fica onde está.
        if (state == rendered) return
        rendered = state
        views.menuWidget.renderWidgetSwitch(
            state.widget,
            onHint = getString(R.string.menu_widget_on_hint),
            offHint = getString(R.string.widget_row_off_hint)
        )
        views.menuTheme.selectedIndex = state.theme.ordinal
        views.menuExport.isEnabled = !state.exporting
        views.menuExport.label =
            getString(if (state.exporting) R.string.backup_exporting else R.string.settings_export)
    }

    private fun animateIn(views: HeaderMenuBinding) {
        views.root.alpha = 0f
        views.menuCard.scaleX = START_SCALE
        views.menuCard.scaleY = START_SCALE
        // Só com a janela pronta: antes, o tempo de abri-la comeria o começo do movimento.
        views.root.doOnPreDraw {
            views.root.animate().alpha(1f).setDuration(FADE_IN_MILLIS).setInterpolator(LinearInterpolator())
            views.menuCard.animate().scaleX(1f).scaleY(1f).setDuration(OPEN_MILLIS).setInterpolator(EASING)
        }
    }

    /** Fecha e, se a pessoa escolheu algo, avisa. Só o primeiro toque vale. */
    private fun close(action: HeaderMenuAction? = null) {
        val views = binding ?: return
        if (views.menuRoot.closing) return
        views.menuRoot.closing = true
        views.root.animate().alpha(0f).setDuration(CLOSE_MILLIS).setInterpolator(LinearInterpolator())
            .withEndAction { finish(action) }
    }

    private fun finish(action: HeaderMenuAction?) {
        val activityFragments = requireActivity().supportFragmentManager
        val button = binding?.menuRoot?.anchor
        // Já invisível, o menu só sai depois de o destino ser aberto: a tela de trás não volta a ter o
        // foco nem os toques entre os dois.
        if (action != null) activityFragments.setFragmentResult(RESULT, bundleOf(KEY_ACTION to action.name))
        // Quem saiu do app no meio da saída já tem o estado salvo: no pior caso, o menu volta aberto.
        dismissAllowingStateLoss()
        if (action == null) button?.takeAccessibilityFocus()
    }

    companion object {
        const val RESULT = "header_menu"
        private const val TAG = "header_menu"
        private const val KEY_ACTION = "action"

        private const val OPEN_MILLIS = 240L
        private const val FADE_IN_MILLIS = 120L
        private const val CLOSE_MILLIS = 140L
        private const val START_SCALE = 0.86f
        private val EASING = PathInterpolator(0.2f, 0f, 0f, 1f)

        fun action(result: Bundle): HeaderMenuAction =
            HeaderMenuAction.valueOf(requireNotNull(result.getString(KEY_ACTION)))

        /** @param manager o `childFragmentManager` da aba, que tem o botão no cabeçalho. */
        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) HeaderMenu().show(manager, TAG)
        }

        /** Fecha sem animação o menu que estiver aberto. @param manager o mesmo de [show]. */
        fun dismiss(manager: FragmentManager) {
            (manager.findFragmentByTag(TAG) as HeaderMenu?)?.dismiss()
        }
    }
}
