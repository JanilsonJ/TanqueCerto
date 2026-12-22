package com.tanquecerto.app.ui.vehicle

import android.graphics.Rect
import android.os.Bundle
import android.view.View
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import com.tanquecerto.app.ui.common.FieldView

/** Um passo do cadastro: desenha o rascunho que a [VehicleFormActivity] guarda. */
abstract class StepFragment : Fragment() {

    protected val form: VehicleFormActivity get() = requireActivity() as VehicleFormActivity

    abstract fun render()

    // Depois de o Android devolver o estado das views, para o rascunho ter a última palavra.
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        bind()
        render()
    }

    /** Preenche os campos com o rascunho e só então liga os ouvintes. */
    protected abstract fun bind()

    /** Rola até o campo, foca e avisa pelo tato; o leitor de tela lê a mensagem junto do foco. */
    protected fun pointTo(field: FieldView, view: View) {
        ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.REJECT)
        field.editText.requestFocus()
        field.post { field.requestRectangleOnScreen(Rect(0, 0, field.width, field.height)) }
    }
}
