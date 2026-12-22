package com.tanquecerto.app.overlay

import android.app.ActivityManager
import android.content.Context
import android.content.Intent

/** O que fazer com a tela principal ao abrir o cadastro pelo widget. */
internal enum class MainScreen {
    /** O app está fechado: a tela principal é criada por baixo. */
    CREATE,

    /** Só a tela principal está aberta: é refeita, para voltar do cadastro cair no Início. */
    RECREATE,

    /** Há telas sobre ela, talvez um cadastro pela metade: nada é tocado. */
    KEEP
}

internal fun mainScreenFor(activitiesInTask: Int?): MainScreen = when (activitiesInTask) {
    null, 0 -> MainScreen.CREATE
    1 -> MainScreen.RECREATE
    else -> MainScreen.KEEP
}

/** Abre [form] de modo que, ao terminar, a pessoa caia no app e não no do posto. */
internal fun Context.startForm(form: Intent) {
    val tasks = getSystemService(ActivityManager::class.java).appTasks
    val plan = mainScreenFor(tasks.firstOrNull()?.taskInfo?.numActivities)
    if (plan == MainScreen.KEEP) {
        startActivity(form.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return
    }
    // O mesmo intent do ícone: assim tocar nele depois traz esta tarefa, sem empilhar outra tela.
    val main = checkNotNull(packageManager.getLaunchIntentForPackage(packageName)) { "App sem tela inicial" }
    main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (plan == MainScreen.RECREATE) main.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    startActivities(arrayOf(main, form))
}
