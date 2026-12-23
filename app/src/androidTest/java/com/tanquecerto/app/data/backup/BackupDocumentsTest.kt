package com.tanquecerto.app.data.backup

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupContent
import com.tanquecerto.app.domain.backup.BackupEncoder
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupOrigin
import com.tanquecerto.app.domain.backup.BackupPhoto
import com.tanquecerto.app.domain.backup.BackupPlace
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.BackupSection
import com.tanquecerto.app.domain.backup.BackupVehicle
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Arquivos de verdade, por `content://`. Só mexe em pastas próprias, dentro do cache. */
@RunWith(AndroidJUnit4::class)
class BackupDocumentsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val documents = BackupDocuments(context.contentResolver)

    /** Dentro da única pasta que o FileProvider do app aceita, para ter uma URI `content://`. */
    private val shared = File(context.cacheDir, "shared_vehicles/teste-${System.nanoTime()}").apply { mkdirs() }
    private val filesDir = File(context.cacheDir, "teste-fotos-${System.nanoTime()}").apply { mkdirs() }
    private val images = VehicleImages(filesDir) { null }
    private val opener = BackupOpener({ documents.read(it, MAX_BYTES) }, images::isStandard)

    private val vehicle = Vehicle("a", "Onix", EngineType.FLEX, Consumption.of(ethanol = 9.0, gasoline = 13.0))
    private val origin = BackupOrigin(createdAtMillis = 1_766_401_200_000, appVersion = "teste")

    @After
    fun clean() {
        shared.deleteRecursively()
        filesDir.deleteRecursively()
    }

    private fun uriOf(name: String, content: ByteArray? = null): Uri {
        val file = File(shared, name)
        content?.let(file::writeBytes)
        return SharedVehicleFiles.uriOf(context, file)
    }

    private fun jpeg(width: Int, height: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG): ByteArray =
        ByteArrayOutputStream().also {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(format, 80, it)
        }.toByteArray()

    private fun backupWith(photo: ByteArray) = BackupEncoder.encode(
        BackupFile.Full(
            origin,
            BackupContent(
                vehicles = listOf(BackupVehicle(vehicle, BackupPhoto.of(photo))),
                selectedVehicleId = "a",
                settings = UserSettings(AppTheme.SYSTEM, true, true, 0.15, ButtonPosition(ButtonSide.LEFT)),
                monitoredApps = emptySet(),
                refuels = emptyList(),
                priceReadings = emptyList(),
                comparisons = emptyList()
            )
        )
    ).toByteArray()

    @Test
    fun writingShortensALongerFileAndReadsBackTheSame() {
        val uri = uriOf("a.json", ByteArray(10_000) { 1 })
        val content = "novo".toByteArray()

        assertFalse(documents.destination(uri).isEmpty())
        assertEquals(WriteOutcome.WRITTEN, documents.destination(uri).write(content))

        assertArrayEquals(content, (documents.read(uri, MAX_BYTES) as BackupDocuments.Reading.Bytes).value)
    }

    @Test
    fun onlyAFileWithoutContentIsEmpty() {
        assertTrue(documents.destination(uriOf("vazio.json", ByteArray(0))).isEmpty())
        assertFalse(documents.destination(uriOf("sumiu.json")).isEmpty())
    }

    @Test
    fun largeFileIsRefusedAndMissingOrForeignAddressIsUnavailable() {
        assertEquals(BackupDocuments.Reading.TooLarge, documents.read(uriOf("a.json", ByteArray(11)), maxBytes = 10))
        listOf(
            uriOf("sumiu.json"),
            Uri.parse("content://app.que.nao.existe/a"),
            Uri.fromFile(File(shared, "a.json")),
            Uri.parse("https://exemplo.com/a.json")
        ).forEach { assertEquals(it.toString(), BackupDocuments.Reading.Unavailable, documents.read(it, MAX_BYTES)) }
        val missing = documents.destination(Uri.parse("content://app.que.nao.existe/a"))
        assertFalse(missing.isEmpty())
        assertEquals(WriteOutcome.NOT_STARTED, missing.write(ByteArray(1)))
        missing.discard()
    }

    /** O provedor recusa sair da pasta compartilhada, onde ficam os dados do app. */
    @Test
    fun sharedAddressCannotLeaveItsFolder() {
        val name = "${context.packageName}.files"
        val escaped = Uri.parse("content://$name/veiculos/..%2F..%2Fshared_prefs%2Ftanquecerto_settings.xml")

        assertEquals(BackupDocuments.Reading.Unavailable, documents.read(escaped, MAX_BYTES))
    }

    @Test
    fun onlyAPhotoThatOpensIsAccepted() {
        val photo = jpeg(40, 30)

        val ready = opener.open(uriOf("a.json", backupWith(photo)), "novo") as OpenedBackup.Ready
        assertArrayEquals(photo, (ready.file as BackupFile.Full).content.vehicles.single().photo?.bytes())

        val refused = OpenedBackup.Refused(
            BackupProblem.InvalidValue(BackupPlace(BackupSection.VEHICLE, 1, "photoJpegBase64"))
        )
        val startOnly = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)
        assertEquals(refused, opener.open(uriOf("b.json", backupWith(startOnly)), "novo"))
        assertEquals(refused, opener.open(uriOf("c.json", backupWith(jpeg(2_000, 10))), "novo"))
    }

    @Test
    fun storedPhotoIsReadAsItIsAndConvertedOnlyWhenOutOfTheStandard() {
        val standard = File(filesDir, "padrao.jpg").apply { writeBytes(jpeg(40, 30)) }
        val old = File(filesDir, "antiga.png").apply { writeBytes(jpeg(2_000, 1_000, Bitmap.CompressFormat.PNG)) }
        val broken = File(filesDir, "quebrada.jpg").apply { writeText("nada") }

        assertArrayEquals(standard.readBytes(), images.read(standard.path))
        assertTrue(images.isStandard(requireNotNull(images.read(old.path))))
        assertNull(images.read(broken.path))
        assertNull(images.read(File(filesDir, "sumiu.jpg").path))
    }

    /** Do botão de compartilhar até a abertura do outro lado, com os endereços de verdade. */
    @Test
    fun sharedVehicleOpensThroughItsAddress() {
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getCacheDir(): File = File(shared, "cache")
        }
        val created = requireNotNull(SharedVehicleFiles.from(isolated).create(vehicle))

        val opened = opener.open(SharedVehicleFiles.uriOf(context, created), "novo") as OpenedBackup.Ready

        assertEquals(vehicle.copy(id = "novo"), (opened.file as BackupFile.SharedVehicle).vehicle)
    }

    private companion object {
        const val MAX_BYTES = 1_000_000
    }
}
