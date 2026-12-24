package com.tanquecerto.app.ui.common

/**
 * Dois toques rápidos abririam duas telas: depois do primeiro, nenhum outro vale até a tela de origem
 * voltar à frente. Ela chama [release] no `onResume`.
 */
class OpenOnce {
    var isOpening = false
        private set

    fun open(start: () -> Unit) = openIf {
        start()
        true
    }

    /** Para o que pode não abrir, como um seletor que o celular não tem: com `false`, o próximo toque vale. */
    fun openIf(start: () -> Boolean) {
        if (!isOpening) isOpening = start()
    }

    fun release() {
        isOpening = false
    }
}
