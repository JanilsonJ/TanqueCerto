package com.tanquecerto.app.overlay

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.tanquecerto.app.domain.reading.ScreenBox
import com.tanquecerto.app.domain.reading.ScreenText

/**
 * Percorre a árvore de um app e devolve os textos na ordem em que aparecem nela, com a posição na
 * tela. Só pode ser chamado em resposta a um toque da pessoa.
 *
 * Nós fora da área visível não são filtrados: os preços costumam estar abaixo da dobra, e falta
 * conferir em aparelho se o filtro os esconderia. As posições vão como o Android as informa; quem
 * decide se prestam é o domínio.
 */
internal object AccessibilityTextReader {
    /**
     * Uma tela tem centenas de nós. O limite existe porque a árvore é montada pelo outro app: com
     * defeito, ela pode não ter fim.
     */
    private const val MAX_NODES = 5_000

    /** Assume a posse de [root] e de todos os filhos obtidos, devolvendo cada um ao Android. */
    fun read(root: AccessibilityNodeInfo): List<ScreenText> {
        val texts = mutableListOf<ScreenText>()
        // Pilha própria, e não recursão: a profundidade também é do outro app.
        val pending = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        var visited = 0
        try {
            while (pending.isNotEmpty() && visited < MAX_NODES) {
                val node = pending.removeLast()
                try {
                    collect(node, texts)
                    for (index in node.childCount - 1 downTo 0) node.getChild(index)?.let(pending::addLast)
                } finally {
                    release(node)
                }
                visited++
            }
        } finally {
            pending.forEach(::release)
        }
        return texts
    }

    private fun collect(node: AccessibilityNodeInfo, texts: MutableList<ScreenText>) {
        val found = listOf(node.text, node.contentDescription).mapNotNull { it?.toString()?.trim() }
            .filter(String::isNotEmpty)
        if (found.isEmpty()) return
        val bounds = Rect().also(node::getBoundsInScreen)
        val box = ScreenBox(bounds.left, bounds.top, bounds.right, bounds.bottom)
        found.mapTo(texts) { ScreenText(it, box) }
    }

    @Suppress("DEPRECATION") // Sem efeito desde o Android 13; antes, devolve o nó.
    private fun release(node: AccessibilityNodeInfo) = node.recycle()
}
