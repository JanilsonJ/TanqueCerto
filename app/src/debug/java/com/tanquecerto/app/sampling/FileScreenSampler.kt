package com.tanquecerto.app.sampling

import android.content.Context
import android.util.Log
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.reading.ScreenText
import com.tanquecerto.app.overlay.ScreenSampler
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Grava cada tela, já anonimizada, no armazenamento interno do app. O texto original nunca chega ao
 * disco nem ao log.
 */
internal class FileScreenSampler(
    private val directory: File,
    private val executor: Executor,
    private val now: () -> LocalDateTime = LocalDateTime::now,
    private val logFailure: (IOException) -> Unit = { Log.w(LOG_TAG, "Falha ao salvar a amostra", it) }
) : ScreenSampler {

    override fun save(appPackage: String, texts: List<ScreenText>, reading: ScreenReading) {
        val moment = now()
        executor.execute {
            val sample = ScreenSample(
                origin = SampleOrigin.DEVICE,
                texts = SampleAnonymizer.anonymize(texts),
                appPackage = appPackage,
                date = moment.toLocalDate().toString(),
                read = reading.quotes
            )
            try {
                write(moment, ScreenSampleCodec.encode(sample))
            } catch (error: IOException) {
                logFailure(error)
            }
        }
    }

    private fun write(moment: LocalDateTime, json: String) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Pasta de amostras indisponível")
        File(directory, "tela-${moment.format(fileTime)}.json").writeText(json)
        // O nome começa pela data: a ordem alfabética é a ordem em que foram feitas.
        val oldest = directory.listFiles().orEmpty().sortedByDescending { it.name }.drop(MAX_FILES)
        for (file in oldest) if (!file.delete()) throw IOException("Não foi possível apagar ${file.name}")
    }

    companion object {
        const val MAX_FILES = 50
        private const val DIRECTORY = "screen_samples"
        private const val LOG_TAG = "TanqueCerto"
        private val fileTime = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss-SSS")

        /** Do processo, como o do catálogo: o serviço pode ser religado várias vezes nele. */
        private val writer = Executors.newSingleThreadExecutor()

        fun from(context: Context) = FileScreenSampler(File(context.filesDir, DIRECTORY), writer)
    }
}
