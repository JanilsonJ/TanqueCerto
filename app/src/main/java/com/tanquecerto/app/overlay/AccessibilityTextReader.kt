package com.tanquecerto.app.overlay

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Percorre a árvore de um app e devolve os textos na ordem em que aparecem nela. Só pode ser chamado
 * em resposta a um toque da pessoa.
 *
 * Nós fora da área visível não são filtrados: os preços costumam estar abaixo da dobra, e falta
 * conferir em aparelho se o filtro os esconderia.
 */
internal object AccessibilityTextReader {

    /** Assume a posse de [root] e de todos os filhos obtidos, devolvendo cada um ao Android. */
    fun read(root: AccessibilityNodeInfo): List<String> = mutableListOf<String>().also { collect(root, it) }

    private fun collect(node: AccessibilityNodeInfo, texts: MutableList<String>) {
        try {
            add(node.text, texts)
            add(node.contentDescription, texts)
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { collect(it, texts) }
            }
        } finally {
            @Suppress("DEPRECATION") // Sem efeito desde o Android 13; antes, devolve o nó.
            node.recycle()
        }
    }

    private fun add(value: CharSequence?, texts: MutableList<String>) {
        val text = value?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) texts += text
    }
}
