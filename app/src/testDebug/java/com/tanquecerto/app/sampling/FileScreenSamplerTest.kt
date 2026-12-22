package com.tanquecerto.app.sampling

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.reading.ScreenText
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileScreenSamplerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var moment = LocalDateTime.of(2026, 12, 22, 10, 0)
    private val failures = mutableListOf<IOException>()
    private val texts = listOf("Posto da Maria", "Etanol", "4,09").map(::ScreenText)
    private val reading = ScreenReading(mapOf(Fuel.ETHANOL to listOf(PriceQuote(PricePerLiter(4090)))))

    private fun sampler(directory: File) = FileScreenSampler(directory, Runnable::run, { moment }, failures::add)

    @Test
    fun savesTheScreenWithoutTheOriginalTexts() {
        val directory = File(folder.root, "samples")
        sampler(directory).save("com.exemplo", texts, reading)

        val json = directory.listFiles().orEmpty().single().readText()
        assertFalse("Maria" in json)
        assertEquals(
            ScreenSample(
                origin = SampleOrigin.DEVICE,
                texts = listOf("aaa da aaa", "Etanol", "4,09").map(::ScreenText),
                appPackage = "com.exemplo",
                date = "2026-12-22",
                read = reading.quotes
            ),
            ScreenSampleCodec.decode(json)
        )
    }

    @Test
    fun keepsOnlyTheNewestFiles() {
        val sampler = sampler(folder.root)
        repeat(FileScreenSampler.MAX_FILES + 2) {
            sampler.save("com.exemplo", texts, reading)
            moment = moment.plusSeconds(1)
        }
        val names = folder.root.list().orEmpty().sorted()
        assertEquals(FileScreenSampler.MAX_FILES, names.size)
        assertEquals("tela-2026-12-22-10-00-02-000.json", names.first())
    }

    @Test
    fun aFailureIsReportedAndDoesNotReachTheService() {
        val file = folder.newFile("ocupado")
        sampler(file).save("com.exemplo", texts, reading)
        assertEquals(1, failures.size)
    }
}
