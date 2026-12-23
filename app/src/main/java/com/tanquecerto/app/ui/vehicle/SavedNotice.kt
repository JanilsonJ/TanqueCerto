package com.tanquecerto.app.ui.vehicle

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.view.children
import androidx.core.view.isVisible
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.main.FloatingTabBar

/**
 * O aviso de como o cadastro terminou aparece na tela para a qual a pessoa volta, qualquer que seja, sem que
 * quem abriu o cadastro precise tratar o resultado. Vale uma vez.
 */
internal class SavedNotice private constructor(
    private val message: String
) : Application.ActivityLifecycleCallbacks {

    override fun onActivityResumed(activity: Activity) {
        if (activity is VehicleFormActivity) return
        activity.application.unregisterActivityLifecycleCallbacks(this)
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        AppSnackbar.show(content, message, above = findTabBar(content))
    }

    private fun findTabBar(view: View): View? = when (view) {
        is FloatingTabBar -> view.takeIf { it.isVisible }
        is ViewGroup -> view.children.firstNotNullOfOrNull(::findTabBar)
        else -> null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    companion object {
        fun announce(application: Application, message: String) {
            application.registerActivityLifecycleCallbacks(SavedNotice(message))
        }
    }
}
