package com.tanquecerto.app.ui.onboarding

import android.view.LayoutInflater
import android.view.ViewGroup
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.OnboardingStepBinding

/** Lista numerada; cada passo é lido de uma vez, com o número. */
internal fun ViewGroup.showSteps(steps: Array<CharSequence>) {
    removeAllViews()
    val inflater = LayoutInflater.from(context)
    steps.forEachIndexed { index, step ->
        val row = OnboardingStepBinding.inflate(inflater, this, true)
        row.stepNumber.text = context.getString(R.string.onboarding_step_number, index + 1)
        row.stepText.text = step
    }
}
