package com.tanquecerto.app.overlay

private const val CAPACITY = 64

/**
 * De que app é cada janela, aprendido com os eventos de acessibilidade. Perguntar à própria janela
 * exigiria pedir a raiz dela: antes do Android 13 isso traz o conteúdo junto, e a chamada pode
 * travar o serviço à espera do outro app.
 */
class WindowPackages {
    /** Só as usadas há pouco: janelas fechadas não avisam. */
    private val packages = object : LinkedHashMap<Int, String>(CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>?) = size > CAPACITY
    }

    operator fun get(windowId: Int): String? = packages[windowId]

    /**
     * Devolve `true` se algo mudou. Só a troca de estado da janela ([authoritative]) corrige um
     * pacote já conhecido: conteúdo embutido de outro app pode mudar dentro dela.
     */
    fun learn(windowId: Int, packageName: String?, authoritative: Boolean): Boolean {
        if (windowId < 0 || packageName == null) return false
        val known = packages[windowId]
        if (known == packageName || (known != null && !authoritative)) return false
        packages[windowId] = packageName
        return true
    }
}
