package com.tanquecerto.app.overlay

enum class WindowKind { APPLICATION, OTHER }

/**
 * Uma janela na tela. Cortina de notificações, teclado, barras e as janelas do widget são [WindowKind.OTHER]:
 * aparecer por cima não diz nada sobre qual app está aberto.
 */
data class WindowSnapshot(
    val kind: WindowKind,
    /** `null` quando o Android ainda não entrega o pacote da janela. */
    val packageName: String?,
    val focused: Boolean = false,
    val layer: Int = 0,
    val pictureInPicture: Boolean = false
)

sealed interface FrontApp {
    data class Monitored(val packageName: String) : FrontApp

    /** Há outro app na tela e nenhum dos monitorados. */
    data object Elsewhere : FrontApp

    /** Nada permite decidir: vale o que se sabia antes. */
    data object Unknown : FrontApp
}

/**
 * O Android só lista as janelas que a pessoa consegue tocar. Por isso basta um app monitorado entre
 * elas, mesmo em tela dividida ou atrás de um diálogo de outro app.
 *
 * Com dois monitorados na tela vale o que tem o foco; sem foco em nenhum (ele está no cartão), o que
 * já estava em uso, em [current].
 */
fun frontApp(
    windows: List<WindowSnapshot>,
    current: String?,
    isMonitored: (String) -> Boolean
): FrontApp {
    // O vídeo flutuante fica por cima de tudo sem ser o app que a pessoa está usando.
    val apps = windows.filter { it.kind == WindowKind.APPLICATION && !it.pictureInPicture }
    val monitored = apps
        .filter { window -> window.packageName?.let(isMonitored) == true }
        .maxWithOrNull(
            compareBy<WindowSnapshot> { it.focused }.thenBy { it.packageName == current }.thenBy { it.layer }
        )
        ?.packageName
    return when {
        monitored != null -> FrontApp.Monitored(monitored)
        apps.isEmpty() || apps.any { it.packageName == null } -> FrontApp.Unknown
        else -> FrontApp.Elsewhere
    }
}

/** Em que app monitorado a pessoa está e se ela pediu para o botão sumir até sair dele. */
data class Presence(val appPackage: String? = null, val buttonHidden: Boolean = false) {

    val wantsButton: Boolean get() = appPackage != null && !buttonHidden

    fun after(front: FrontApp): Presence = when (front) {
        FrontApp.Unknown -> this
        FrontApp.Elsewhere -> Presence()
        is FrontApp.Monitored -> if (front.packageName == appPackage) this else Presence(front.packageName)
    }

    fun hideButton(): Presence = copy(buttonHidden = true)
}
