package com.tanquecerto.app.ui.common

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.view.ViewCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.SheetFrameBinding

/**
 * Base de toda gaveta: alça, título, fechar e conteúdo que rola e sobe com o teclado. Como é um
 * fragment, continua aberta ao girar a tela. Exige uma Activity com `Theme.TanqueCerto`.
 */
abstract class AppSheetFragment : BottomSheetDialogFragment() {

    protected abstract fun sheetTitle(): CharSequence

    /** Cria o conteúdo abaixo do título, sem anexá-lo a [parent]. */
    protected abstract fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View

    final override fun getTheme(): Int = R.style.ThemeOverlay_TanqueCerto_BottomSheet

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        (super.onCreateDialog(savedInstanceState) as BottomSheetDialog).apply {
            behavior.skipCollapsed = true
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }

    /**
     * Abre a gaveta com o teclado em [field]. Só vale até o `onViewStateRestored`: o pedido precisa
     * estar na janela antes de ela aparecer, ou o Android o ignora.
     */
    protected fun startTypingIn(field: FieldView) {
        field.editText.requestFocus()
        @Suppress("DEPRECATION") // Antes do Android 11, é este modo que entrega a altura do teclado.
        requireDialog().window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }

    final override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val frame = SheetFrameBinding.inflate(inflater, container, false)
        val title = sheetTitle()
        frame.sheetTitle.text = title
        ViewCompat.setAccessibilityHeading(frame.sheetTitle, true)
        ViewCompat.setAccessibilityPaneTitle(frame.root, title)
        frame.sheetClose.setOnClickListener { dismiss() }
        frame.sheetContent.addView(createContent(inflater, frame.sheetContent, savedInstanceState))
        // Topo e laterais são do BottomSheetBehavior; aqui só a área de baixo e o teclado.
        frame.root.applySystemInsets(top = false, horizontal = false, drawUnderBars = false)
        return frame.root
    }
}
