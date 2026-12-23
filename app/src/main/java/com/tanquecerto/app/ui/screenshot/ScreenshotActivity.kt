package com.tanquecerto.app.ui.screenshot

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.IntentCompat
import androidx.core.graphics.scale
import androidx.core.os.BundleCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.databinding.ActivityScreenshotBinding
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.overlay.CardEvent
import com.tanquecerto.app.overlay.CorrectionFields
import com.tanquecerto.app.overlay.PriceForm
import com.tanquecerto.app.overlay.RememberedPrices
import com.tanquecerto.app.overlay.bindChoice
import com.tanquecerto.app.overlay.resize
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.launchOrExplain
import com.tanquecerto.app.ui.main.MainActivity
import java.util.concurrent.Executors
import kotlin.math.max

/**
 * Lê os preços de um print compartilhado por outro app ou escolhido na galeria. A imagem fica só na
 * memória, e os preços só valem depois de conferidos.
 */
class ScreenshotActivity : AppCompatActivity() {
    private lateinit var binding: ActivityScreenshotBinding
    private lateinit var skeleton: SkeletonController
    private lateinit var fields: CorrectionFields
    private val executor = Executors.newSingleThreadExecutor()

    /** Conta as imagens pedidas: a que ficou para trás não aparece por cima da nova. */
    private var generation = 0
    private var image: Uri? = null

    /** `null` até o print ser lido, ou enquanto ele não abre. */
    private var check: ScreenshotCheck? = null
    private var shownForm: PriceForm? = null

    /** Enquanto desenha, mudanças de texto e de foco são da própria tela, não da pessoa. */
    private var rendering = false

    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        when {
            uri != null -> open(uri)
            // Desistiu sem nunca ter escolhido: não há o que mostrar.
            image == null -> finish()
        }
    }

    private val isShared: Boolean get() = intent.action == Intent.ACTION_SEND

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityScreenshotBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.screenshot_title)
        binding.screenshotRoot.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.screenshotScroll.applySystemInsets(top = false, horizontal = false)
        ViewCompat.setAccessibilityHeading(binding.screenshotHeading, true)
        // Os campos repetem o mesmo id, e o texto deles vem da conferência salva: o Android não o devolve.
        binding.screenshotFields.isSaveFromParentEnabled = false
        fields = CorrectionFields(binding.screenshotFields) { if (!rendering) send(it) }
        skeleton = SkeletonController(
            binding.screenshotSkeleton,
            binding.screenshotContent,
            binding.screenshotFailed,
            getString(R.string.screenshot_loading),
            getString(R.string.screenshot_loaded)
        )
        binding.screenshotHeader.setOnBackClickListener { finish() }
        binding.screenshotOther.setOnClickListener { pick() }
        binding.screenshotFailed.setOnActionClickListener(::pick)
        binding.screenshotFailed.setOnSecondaryActionClickListener { showCheck(ScreenReading(emptyMap())) }

        if (savedInstanceState != null) restore(savedInstanceState) else start()
    }

    private fun start() {
        if (!isShared) {
            pick()
            return
        }
        val shared = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        if (shared != null) open(shared) else skeleton.showError()
    }

    private fun restore(state: Bundle) {
        image = BundleCompat.getParcelable(state, KEY_IMAGE, Uri::class.java)
        check = BundleCompat.getSerializable(state, KEY_CHECK, ScreenshotCheck::class.java)
        if (check != null) {
            render()
            skeleton.showContent()
        }
        val chosen = image
        when {
            chosen != null -> load(chosen)
            // O outro app não mandou imagem nenhuma; sem isso, é o seletor que está por cima.
            isShared && check == null -> skeleton.showError()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(KEY_IMAGE, image)
        outState.putSerializable(KEY_CHECK, check)
    }

    override fun onDestroy() {
        skeleton.cancel()
        executor.shutdown()
        super.onDestroy()
    }

    private fun pick() {
        val opened = launchOrExplain(binding.root) {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        // Sem imagem para escolher, ainda dá para digitar.
        if (!opened && image == null) skeleton.showError()
    }

    private fun open(uri: Uri) {
        image = uri
        check = null
        shownForm = null
        binding.screenshotImage.setImageDrawable(null)
        load(uri)
    }

    /** Abre a imagem e, se ela ainda não foi lida, lê os preços. Recriar a tela só repõe a miniatura. */
    private fun load(uri: Uri) {
        val current = ++generation
        val read = check == null
        if (read) skeleton.showLoading()
        val resolver = applicationContext.contentResolver
        executor.execute {
            val decoded = ScreenshotDecoder(resolver::openInputStream).decode(uri)
            val reading = if (read) decoded?.let { ScreenshotReader.read(applicationContext, it) } else null
            val thumbnail = decoded?.let(::thumbnailOf)
            runOnUiThread {
                if (!isDestroyed && current == generation) {
                    showImage(thumbnail)
                    if (read) if (reading != null) showCheck(reading) else skeleton.showError()
                }
            }
        }
    }

    /** A imagem inteira só serve para a leitura; na tela, seria memória à toa. */
    private fun thumbnailOf(image: Bitmap): Bitmap {
        val side = max(image.width, image.height)
        if (side <= THUMBNAIL_SIDE) return image
        return image.scale(
            (image.width * THUMBNAIL_SIDE / side).coerceAtLeast(1),
            (image.height * THUMBNAIL_SIDE / side).coerceAtLeast(1)
        ).also { image.recycle() }
    }

    private fun showImage(thumbnail: Bitmap?) {
        binding.screenshotImage.setImageBitmap(thumbnail)
        binding.screenshotImage.isVisible = thumbnail != null
    }

    private fun showCheck(reading: ScreenReading) {
        check = ScreenshotCheck(reading, VehicleStore.from(this).getSelectedVehicle().engineOrFlex)
        render()
        skeleton.showContent()
    }

    private fun send(event: CardEvent) {
        val next = check?.reduce(event) ?: return
        check = next
        val approved = next.approved
        if (approved == null) render() else finishWith(approved)
    }

    private fun finishWith(approved: RememberedPrices) {
        val reading = LastReading(approved.prices, System.currentTimeMillis(), null, approved.source)
        LastReadingStore.from(this).save(reading)
        HistoryRepository.from(this).saveComparison(reading, VehicleStore.from(this).getSelectedVehicle())
        // Aberta por outro app, esta tela está na tarefa dele: o resultado precisa ser aberto no nosso.
        if (isShared) {
            startActivity(
                MainActivity.homeIntent(this)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        finish()
    }

    private fun render() {
        val state = check?.state ?: return
        rendering = true
        when (state) {
            is ScreenshotState.SeveralPrices -> showChoices(state)
            is ScreenshotState.Checking -> showFields(state)
        }
        rendering = false
    }

    private fun showChoices(state: ScreenshotState.SeveralPrices) {
        showSection(R.string.widget_several_prices, null, R.string.screenshot_continue, CardEvent.PriceOptionsConfirmed)
        binding.screenshotChoices.isVisible = true
        binding.screenshotFields.isVisible = false
        binding.screenshotError.isVisible = false
        val rows = binding.screenshotChoices.resize(state.choices.size, R.layout.widget_price_choice)
        rows.zip(state.choices).forEach { (row, choice) ->
            row.bindChoice(choice) { send(CardEvent.PriceOptionChosen(choice.fuel, it)) }
        }
    }

    private fun showFields(state: ScreenshotState.Checking) {
        val (title, text) = when (state.finding) {
            Finding.PRICES -> R.string.screenshot_check_title to R.string.screenshot_check_text
            Finding.PROMO_PRICES -> R.string.screenshot_check_title to R.string.screenshot_check_promo
            Finding.OTHER_FUELS -> R.string.screenshot_nothing_title to R.string.screenshot_other_fuels_text
            Finding.NOTHING -> R.string.screenshot_nothing_title to R.string.screenshot_nothing_text
        }
        showSection(title, text, R.string.widget_compare, CardEvent.PricesSubmitted)
        binding.screenshotChoices.isVisible = false
        binding.screenshotFields.isVisible = true
        binding.screenshotError.isVisible = state.missingPrice
        fields.show(state.fuels, state.form, shownForm)
        shownForm = state.form
    }

    private fun showSection(@StringRes title: Int, @StringRes text: Int?, @StringRes action: Int, onAction: CardEvent) {
        binding.screenshotHeading.setText(title)
        binding.screenshotText.isVisible = text != null
        text?.let(binding.screenshotText::setText)
        binding.screenshotSubmit.setText(action)
        binding.screenshotSubmit.setOnClickListener { send(onAction) }
    }

    companion object {
        private const val KEY_IMAGE = "image"
        private const val KEY_CHECK = "check"
        private const val THUMBNAIL_SIDE = 1280

        /** Para quem já está no app: abre direto na escolha do print. */
        fun newIntent(context: Context): Intent = Intent(context, ScreenshotActivity::class.java)
    }
}
