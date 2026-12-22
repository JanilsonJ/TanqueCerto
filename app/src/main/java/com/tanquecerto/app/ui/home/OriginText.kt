package com.tanquecerto.app.ui.home

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.data.ReadingSource

/** "Preços lidos hoje às 8h42, no app X." */
fun Context.originText(origin: ReadingOrigin): String {
    val moment = when (val moment = origin.moment) {
        is ReadingMoment.Today -> getString(R.string.home_moment_today, clockText(moment.time))
        is ReadingMoment.Yesterday -> getString(R.string.home_moment_yesterday, clockText(moment.time))
        is ReadingMoment.OnDate -> getString(R.string.home_moment_date, dateText(moment))
    }
    return when (origin.source) {
        ReadingSource.TYPED -> getString(R.string.home_origin_typed, moment)
        ReadingSource.SCREEN -> origin.appName
            ?.let { getString(R.string.home_origin_read_app, moment, it) }
            ?: getString(R.string.home_origin_read, moment)
    }
}
