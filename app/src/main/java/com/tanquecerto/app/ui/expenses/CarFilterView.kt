package com.tanquecerto.app.ui.expenses

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.HorizontalScrollView
import androidx.core.view.children
import com.google.android.material.chip.Chip
import com.tanquecerto.app.databinding.ExpensesFilterBinding
import com.tanquecerto.app.databinding.ExpensesFilterChipBinding

/** Um botão do filtro; [id] nulo é o de todos os veículos. */
data class FilterOption(val id: String?, val name: String, val spoken: String = name)

/** Os botões do filtro por veículo, em uma linha que rola para o lado até o escolhido. */
class CarFilterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : HorizontalScrollView(context, attrs) {

    var onChoose: ((String?) -> Unit)? = null

    private val group = ExpensesFilterBinding.inflate(LayoutInflater.from(context), this, true).root
    private val chips get() = group.children.filterIsInstance<Chip>().toList()
    private var options: List<FilterOption> = emptyList()
    private var selectedId: String? = null
    private var revealSelected = false

    fun show(options: List<FilterOption>, selectedId: String?) {
        // Sem ouvinte enquanto o código marca o filtro atual.
        group.setOnCheckedStateChangeListener(null)
        if (options != this.options || selectedId != this.selectedId) revealSelected = true
        this.selectedId = selectedId
        // Recriar os botões a cada escolha tiraria deles o foco do leitor de tela.
        if (options != this.options) {
            this.options = options
            group.removeAllViews()
            options.forEach(::addChip)
        }
        group.check(chips[options.indexOfFirst { it.id == selectedId }].id)
        group.setOnCheckedStateChangeListener { _, checked ->
            val index = chips.indexOfFirst { it.id == checked.singleOrNull() }
            if (index >= 0) onChoose?.invoke(this.options[index].id)
        }
        requestLayout()
    }

    private fun addChip(option: FilterOption) {
        val chip = ExpensesFilterChipBinding.inflate(LayoutInflater.from(context), group, true).root
        chip.text = option.name
        chip.contentDescription = option.spoken
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (!revealSelected) return
        revealSelected = false
        val chip = chips.first { it.isChecked }
        // O respiro dos lados faz parte do trecho: o primeiro botão aparece com a margem da tela.
        val start = group.left + chip.left - paddingLeft
        val end = group.left + chip.right + paddingRight
        scrollTo(scrollToReveal(scrollX, start, end, width), 0)
    }
}
