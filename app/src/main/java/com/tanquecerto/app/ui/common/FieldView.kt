package com.tanquecerto.app.ui.common

import android.animation.AnimatorInflater
import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.util.AttributeSet
import android.util.SparseArray
import android.view.LayoutInflater
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.content.withStyledAttributes
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ViewFieldBinding
import com.tanquecerto.app.domain.Fuel
import kotlin.math.ceil

/**
 * Campo com rótulo acima, caixa e mensagem de erro. O texto e o erro sobrevivem à recriação da tela,
 * desde que o campo tenha `android:id`.
 *
 * Atributos: `app:fieldLabel`, `app:fieldShowLabel`, `app:fieldHint`, `app:fieldPrefix`,
 * `app:fieldSuffix`, `app:fieldFuel`, `app:fieldSearch`, `android:inputType`, `android:imeOptions`,
 * `android:maxLength`.
 */
class FieldView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs), RequiredWidth {

    private val binding: ViewFieldBinding

    /** Para ouvintes, foco e ação do teclado. */
    val editText: EditText get() = binding.fieldInput

    var text: String
        get() = binding.fieldInput.text?.toString().orEmpty()
        set(value) {
            binding.fieldInput.setText(value)
            binding.fieldInput.setSelection(binding.fieldInput.length())
        }

    /** Mensagem que diz o que fazer; nulo volta ao estado normal. */
    var error: CharSequence? = null
        set(value) {
            field = value
            binding.fieldError.text = value
            binding.fieldError.isVisible = value != null
            binding.fieldBox.isActivated = value != null
            binding.fieldLabel.isActivated = value != null
        }

    /** A pessoa saiu do campo: é quando ele se valida. */
    var onFocusLost: (() -> Unit)? = null

    var label: CharSequence
        get() = binding.fieldLabel.text
        set(value) {
            binding.fieldLabel.text = value
        }

    var prefix: CharSequence?
        get() = binding.fieldPrefix.text.takeIf { it.isNotEmpty() }
        set(value) {
            binding.fieldPrefix.text = value
            binding.fieldPrefix.isVisible = !value.isNullOrEmpty()
        }

    var suffix: CharSequence?
        get() = binding.fieldSuffix.text.takeIf { it.isNotEmpty() }
        set(value) {
            binding.fieldSuffix.text = value
            binding.fieldSuffix.isVisible = !value.isNullOrEmpty()
        }

    var fuel: Fuel? = null
        set(value) {
            field = value
            binding.fieldFuel.isVisible = value != null
            if (value != null) binding.fieldFuel.fuel = value
        }

    private var search = false

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_field, this)
        binding = ViewFieldBinding.bind(this)
        // Com o mesmo id em todos os campos, o Android devolveria o foco ao primeiro ao recriar a tela.
        binding.fieldInput.id = generateViewId()
        binding.fieldLabel.labelFor = binding.fieldInput.id
        stateListAnimator = AnimatorInflater.loadStateListAnimator(context, R.animator.ds_enabled_alpha)
        // O erro pertence ao campo: o leitor de tela o lê junto quando o foco chega.
        binding.fieldInput.accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.isContentInvalid = error != null
                info.error = error
            }
        }
        binding.fieldInput.setOnFocusChangeListener { _, focused ->
            binding.fieldBox.isSelected = focused
            if (!focused) onFocusLost?.invoke()
        }
        binding.fieldInput.doAfterTextChanged { renderClear() }
        binding.fieldClear.setOnClickListener {
            binding.fieldInput.text?.clear()
            binding.fieldInput.requestFocus()
        }
        context.withStyledAttributes(attrs, R.styleable.FieldView) { applyAttributes(this) }
        renderClear()
    }

    private fun applyAttributes(values: android.content.res.TypedArray) {
        search = values.getBoolean(R.styleable.FieldView_fieldSearch, false)
        binding.fieldLabel.isVisible = values.getBoolean(R.styleable.FieldView_fieldShowLabel, true)
        label = values.getText(R.styleable.FieldView_fieldLabel) ?: ""
        // Sem rótulo na tela (busca), o nome do campo ainda precisa ser falado: vira o texto de exemplo.
        binding.fieldInput.hint = values.getText(R.styleable.FieldView_fieldHint)
            ?: label.takeIf { binding.fieldLabel.isGone }
        prefix = values.getText(R.styleable.FieldView_fieldPrefix)
        suffix = values.getText(R.styleable.FieldView_fieldSuffix)
        val fuelIndex = values.getInt(R.styleable.FieldView_fieldFuel, -1)
        fuel = Fuel.entries.getOrNull(fuelIndex)
        binding.fieldSearchIcon.isVisible = search
        if (search) {
            binding.fieldBox.minimumHeight = resources.getDimensionPixelSize(R.dimen.ds_search_height)
        }
        val inputType = values.getInt(R.styleable.FieldView_android_inputType, InputType.TYPE_CLASS_TEXT)
        setInputType(inputType)
        binding.fieldInput.imeOptions =
            values.getInt(R.styleable.FieldView_android_imeOptions, EditorInfo.IME_NULL)
        val maxLength = values.getInt(R.styleable.FieldView_android_maxLength, -1)
        if (maxLength >= 0) binding.fieldInput.filters = arrayOf(InputFilter.LengthFilter(maxLength))
    }

    fun setInputType(inputType: Int) {
        val decimal = inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER &&
            inputType and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0
        if (search) {
            // O texto de exemplo é o único nome visível da busca: precisa quebrar em linhas, não ser
            // cortado. O tipo sem a marca de várias linhas mantém o teclado com a ação de buscar.
            binding.fieldInput.inputType = inputType or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            binding.fieldInput.setRawInputType(inputType)
        } else if (decimal) {
            // O teclado numérico padrão recusa a vírgula.
            binding.fieldInput.keyListener = DigitsKeyListener.getInstance(DECIMAL_CHARS)
            binding.fieldInput.setRawInputType(inputType)
        } else {
            binding.fieldInput.inputType = inputType
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        binding.fieldInput.isEnabled = enabled
        binding.fieldClear.isEnabled = enabled
    }

    private fun renderClear() {
        binding.fieldClear.isVisible = search && !binding.fieldInput.text.isNullOrEmpty()
    }

    /** Largura para caber o que envolve o campo mais um número como "00,00". */
    override fun requiredWidth(): Int {
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val around = listOf(binding.fieldFuel, binding.fieldPrefix, binding.fieldSuffix, binding.fieldSearchIcon)
            .filterNot { it.isGone }
            .sumOf {
                it.measure(unspecified, unspecified)
                it.measuredWidth + resources.getDimensionPixelSize(R.dimen.ds_field_gap)
            }
        val number = ceil(binding.fieldInput.paint.measureText(context.getString(R.string.ds_field_sample))).toInt()
        return around + number + binding.fieldBox.paddingLeft + binding.fieldBox.paddingRight
    }

    // Todos os campos inflam o mesmo layout; o estado fica no próprio FieldView para não se misturar.
    override fun dispatchSaveInstanceState(container: SparseArray<Parcelable>) {
        dispatchFreezeSelfOnly(container)
    }

    override fun dispatchRestoreInstanceState(container: SparseArray<Parcelable>) {
        dispatchThawSelfOnly(container)
    }

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(KEY_SUPER, super.onSaveInstanceState())
        putString(KEY_TEXT, text)
        putCharSequence(KEY_ERROR, error)
        putBoolean(KEY_FOCUSED, editText.hasFocus())
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is Bundle) {
            super.onRestoreInstanceState(state)
            return
        }
        @Suppress("DEPRECATION")
        super.onRestoreInstanceState(state.getParcelable(KEY_SUPER))
        text = state.getString(KEY_TEXT).orEmpty()
        error = state.getCharSequence(KEY_ERROR)
        if (state.getBoolean(KEY_FOCUSED)) editText.requestFocus()
    }

    private companion object {
        const val DECIMAL_CHARS = "0123456789,."
        const val KEY_SUPER = "super"
        const val KEY_TEXT = "text"
        const val KEY_ERROR = "error"
        const val KEY_FOCUSED = "focused"
    }
}
