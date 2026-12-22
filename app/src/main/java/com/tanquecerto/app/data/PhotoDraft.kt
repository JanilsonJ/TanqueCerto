package com.tanquecerto.app.data

/**
 * Foto escolhida no formulário, antes de salvar. [discard] recebe só arquivos criados pelo próprio
 * formulário; a foto do carro salvo quem apaga é a [VehicleStore], depois de gravar.
 */
class PhotoDraft(
    private val original: String?,
    current: String?,
    private val discard: (String) -> Unit
) {
    /** `null` quando o carro usa o desenho. */
    var current: String? = current
        private set

    fun choose(path: String?) {
        val previous = current
        current = path
        if (previous != path) release(previous)
    }

    /** O formulário fechou: o que foi escolhido e não salvo não pode sobrar em disco. */
    fun abandon() = release(current)

    private fun release(path: String?) {
        if (path != null && path != original) discard(path)
    }
}
