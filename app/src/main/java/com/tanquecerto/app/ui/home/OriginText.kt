package com.tanquecerto.app.ui.home

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Quando os preços foram obtidos, em relação a hoje. */
sealed interface ReadingMoment {
    data class Today(val time: LocalTime) : ReadingMoment

    data class Yesterday(val time: LocalTime) : ReadingMoment

    /** [showYear] só quando é de outro ano: "em 20/12" não pode parecer recente. */
    data class OnDate(val date: LocalDate, val showYear: Boolean) : ReadingMoment
}

data class ReadingOrigin(val source: ReadingSource, val moment: ReadingMoment, val appName: String?)

/** "Preços lidos hoje às 8h42, no app X." */
fun Context.originText(origin: ReadingOrigin): String {
    val moment = when (val moment = origin.moment) {
        is ReadingMoment.Today -> getString(R.string.home_moment_today, clockText(moment.time))
        is ReadingMoment.Yesterday -> getString(R.string.home_moment_yesterday, clockText(moment.time))
        is ReadingMoment.OnDate -> getString(R.string.home_moment_date, dateText(moment))
    }
    return when (origin.source) {
        ReadingSource.TYPED -> getString(R.string.home_origin_typed, moment)
        ReadingSource.SCREENSHOT -> getString(R.string.home_origin_screenshot, moment)
        ReadingSource.SCREEN -> origin.appName
            ?.let { getString(R.string.home_origin_read_app, moment, it) }
            ?: getString(R.string.home_origin_read, moment)
    }
}

/** A procedência de uma leitura guardada, vista de agora. */
fun Context.originText(reading: LastReading): String = originText(
    ReadingOrigin(
        source = reading.source,
        moment = readingMoment(reading.readAtMillis, System.currentTimeMillis(), ZoneId.systemDefault()),
        appName = reading.appPackage?.let { MonitoredApps.label(this, it) }
    )
)

fun readingMoment(readAtMillis: Long, nowMillis: Long, zone: ZoneId): ReadingMoment {
    val read = Instant.ofEpochMilli(readAtMillis).atZone(zone)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return when (read.toLocalDate()) {
        today -> ReadingMoment.Today(read.toLocalTime())
        today.minusDays(1) -> ReadingMoment.Yesterday(read.toLocalTime())
        else -> ReadingMoment.OnDate(read.toLocalDate(), showYear = read.year != today.year)
    }
}

/** "8h42". */
fun clockText(time: LocalTime): String = "${time.hour}h${time.minute.toString().padStart(2, '0')}"

/** "20/12", ou "20/12/2025" quando é de outro ano. */
fun dateText(moment: ReadingMoment.OnDate): String {
    val day = moment.date.dayOfMonth.toString().padStart(2, '0')
    val month = moment.date.monthValue.toString().padStart(2, '0')
    return if (moment.showYear) "$day/$month/${moment.date.year}" else "$day/$month"
}
