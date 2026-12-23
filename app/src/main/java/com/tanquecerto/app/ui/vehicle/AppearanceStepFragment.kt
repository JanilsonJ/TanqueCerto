package com.tanquecerto.app.ui.vehicle

import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.RadioButton
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.VehicleItemBodyBinding
import com.tanquecerto.app.databinding.VehicleItemColorBinding
import com.tanquecerto.app.databinding.VehicleStepAppearanceBinding
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.VehicleSceneDrawable
import com.tanquecerto.app.ui.common.VehicleSilhouetteDrawable
import com.tanquecerto.app.ui.common.choose
import com.tanquecerto.app.ui.common.decodeSampled
import com.tanquecerto.app.ui.common.launchOrExplain
import com.tanquecerto.app.ui.common.nameRes
import com.tanquecerto.app.ui.common.paintworkRes
import com.tanquecerto.app.ui.common.vehicleDescription
import java.util.concurrent.Executors
import kotlin.math.min

/** Passo 3: desenho ou foto, e o apelido. */
class AppearanceStepFragment : StepFragment() {
    private var binding: VehicleStepAppearanceBinding? = null
    private var skeleton: SkeletonController? = null
    private var importing = false

    /** Foto pedida por último para a prévia; o resultado de outra é descartado. */
    private var previewPath: String? = null

    private val bodyViews = mutableMapOf<VehicleBody, VehicleItemBodyBinding>()
    private val colorViews = mutableMapOf<CarColor, VehicleItemColorBinding>()

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) form.importPhoto(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        VehicleStepAppearanceBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        previewPath = null
        importing = false
        skeleton = SkeletonController(
            views.photoSkeleton,
            views.previewContent,
            views.photoError,
            getString(R.string.vehicle_photo_saving),
            getString(R.string.vehicle_photo_ready)
        )
        views.photo.clipToOutline = true
        views.carScene.clipToOutline = true
        ViewCompat.setAccessibilityHeading(views.bodyLabel, true)
        ViewCompat.setAccessibilityHeading(views.colorLabel, true)
        createBodies(views)
        createColors(views)
    }

    override fun onDestroyView() {
        skeleton?.cancel()
        skeleton = null
        bodyViews.clear()
        colorViews.clear()
        binding = null
        super.onDestroyView()
    }

    private fun createBodies(views: VehicleStepAppearanceBinding) {
        views.bodies.columnOptions = BODY_COLUMNS
        val brand = MaterialColors.getColor(views.bodies, androidx.appcompat.R.attr.colorPrimary)
        VehicleBody.entries.filter { it.kind == form.draft.body.kind }.forEach { body ->
            val item = VehicleItemBodyBinding.inflate(layoutInflater, views.bodies, false)
            item.bodyImage.setImageDrawable(VehicleSilhouetteDrawable(body, brand))
            item.bodyName.setText(body.labelRes)
            makeRadio(item.root)
            item.root.setOnClickListener {
                form.update { it.copy(body = body) }
                render()
            }
            views.bodies.addView(item.root)
            bodyViews[body] = item
        }
    }

    private fun createColors(views: VehicleStepAppearanceBinding) {
        views.colors.columnOptions = COLOR_COLUMNS
        CarColor.entries.forEach { color ->
            val item = VehicleItemColorBinding.inflate(layoutInflater, views.colors, false)
            val name = getString(color.nameRes(VehicleBody.HATCH))
            item.root.contentDescription = getString(R.string.vehicle_color, name)
            makeRadio(item.root)
            item.root.setOnClickListener {
                form.update { it.copy(color = color) }
                render()
            }
            views.colors.addView(item.root)
            colorViews[color] = item
        }
    }

    private fun makeRadio(view: View) {
        view.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = RadioButton::class.java.name
                info.isCheckable = true
                @Suppress("DEPRECATION")
                info.isChecked = host.isSelected
            }
        }
    }

    override fun bind() {
        val views = requireNotNull(binding)
        val draft = form.draft
        val kind = draft.body.kind
        views.bodyLabel.setText(kind.choose(R.string.vehicle_body_label, R.string.vehicle_body_label_motorcycle))
        val name = views.nameField
        name.label = getString(kind.choose(R.string.vehicle_name_label, R.string.vehicle_name_label_motorcycle))
        // O limite nunca corta um nome antigo mais comprido.
        name.editText.filters =
            arrayOf(InputFilter.LengthFilter(maxOf(MAX_NAME_LENGTH, form.original?.name?.length ?: 0)))
        name.text = draft.name
        name.editText.doAfterTextChanged {
            if (name.text != form.draft.name) form.update { it.copy(name = name.text, nameTouched = true) }
            if (name.error != null) name.error = nameMessage(name.text)
        }
        name.onFocusLost = { name.error = nameMessage(name.text) }
        name.editText.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) submit()
            action == EditorInfo.IME_ACTION_DONE
        }
        views.source.onSelectionChange = { index ->
            form.update { it.copy(photoSelected = index == PHOTO_SEGMENT) }
            render()
            // Com o desenho não há mais por que esperar a foto.
            if (form.draft.savePending && index == DRAWING_SEGMENT) submit()
        }
        val choose = View.OnClickListener {
            launchOrExplain(views.root) {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        views.choosePhoto.setOnClickListener(choose)
        views.changePhoto.setOnClickListener(choose)
        views.removePhoto.setOnClickListener { form.removePhoto() }
        val button = views.footer.primaryButton
        button.setText(
            if (draft.only == null) kind.choose(R.string.vehicle_save_car, R.string.vehicle_save_motorcycle)
            else R.string.vehicle_save
        )
        button.setIconResource(R.drawable.ic_check)
        button.setOnClickListener { submit() }
    }

    override fun render() {
        val views = binding ?: return
        val draft = form.draft
        val photo = draft.photoSelected
        val path = draft.photoPath.takeIf { photo }
        views.source.selectedIndex = if (photo) PHOTO_SEGMENT else DRAWING_SEGMENT
        views.carScene.isVisible = !photo
        views.photo.isVisible = path != null
        views.photoEmpty.isVisible = photo && path == null
        views.photoButtons.isVisible = path != null && draft.importing == null
        views.photoPrivacy.isVisible = photo
        views.drawingOptions.isVisible = !photo
        if (photo) showPhoto(views, path) else showDrawing(views)
        renderSelection(views)
        renderImport(photo && draft.importing != null)
        views.photoError.isVisible = photo && draft.photoProblem != null
        views.photoError.setText(
            if (draft.photoProblem == PhotoProblem.LOST) R.string.vehicle_photo_lost else R.string.vehicle_photo_failed
        )
        views.footer.primaryButton.isBusy = draft.savePending
        views.footer.saveError.isVisible = form.saveFailed
    }

    private fun renderImport(now: Boolean) {
        if (now == importing) return
        importing = now
        if (now) skeleton?.showLoading()
        else skeleton?.showContent(announceLoaded = form.draft.photoProblem == null)
    }

    private fun showDrawing(views: VehicleStepAppearanceBinding) {
        val draft = form.draft
        views.carScene.setImageDrawable(VehicleSceneDrawable(views.carScene.context, draft.body, draft.color))
        views.carScene.contentDescription = vehicleDescription(views.carScene.context, draft.body, draft.color)
    }

    private fun showPhoto(views: VehicleStepAppearanceBinding, path: String?) {
        if (path == previewPath) return
        previewPath = path
        views.photo.setImageDrawable(null)
        if (path == null) return
        // No tamanho em que aparece: uma foto antiga pode ter dezenas de megapixels.
        val width = views.photo.width.takeIf { it > 0 } ?: min(
            resources.displayMetrics.widthPixels,
            resources.getDimensionPixelSize(R.dimen.content_max_width)
        )
        val height = resources.getDimensionPixelSize(R.dimen.vehicle_preview_height)
        decoder.execute {
            val bitmap = decodeSampled(path, width, height)
            views.photo.post {
                if (previewPath != path) return@post
                if (bitmap != null) fadeIn(views, bitmap) else showUnreadable(views)
            }
        }
    }

    private fun fadeIn(views: VehicleStepAppearanceBinding, bitmap: Bitmap) {
        views.photo.setImageBitmap(bitmap)
        views.photo.alpha = 0f
        views.photo.animate().alpha(1f).setDuration(FADE_MILLIS).start()
    }

    /** Arquivo salvo que não abre mais: a pessoa vê o desenho e pode trocar a foto. */
    private fun showUnreadable(views: VehicleStepAppearanceBinding) {
        val draft = form.draft
        views.photo.alpha = 1f
        views.photo.setImageDrawable(VehicleSceneDrawable(views.photo.context, draft.body, draft.color))
    }

    private fun renderSelection(views: VehicleStepAppearanceBinding) {
        val draft = form.draft
        bodyViews.forEach { (body, item) -> item.root.isSelected = body == draft.body }
        val context = views.root.context
        val accent = MaterialColors.getColor(views.root, androidx.appcompat.R.attr.colorPrimary)
        val outline = MaterialColors.getColor(views.root, com.google.android.material.R.attr.colorOutline)
        val ring = resources.getDimensionPixelSize(R.dimen.vehicle_color_ring)
        val stroke = resources.getDimensionPixelSize(R.dimen.vehicle_color_stroke)
        colorViews.forEach { (color, item) ->
            val selected = color == draft.color
            item.root.isSelected = selected
            item.colorCheck.isVisible = selected
            // Branco e prata precisam do sinal escuro.
            val light = color == CarColor.WHITE || color == CarColor.SILVER
            item.colorCheck.imageTintList = ContextCompat.getColorStateList(
                context, if (light) R.color.car_paint_black else R.color.car_paint_white
            )
            item.colorDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(context, color.paintworkRes))
                setStroke(stroke, outline)
            }
            item.colorRing.background = if (!selected) null else GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(ring, accent)
            }
        }
        views.colorLabel.text = getString(R.string.vehicle_color_label, getString(draft.color.nameRes(VehicleBody.HATCH)))
    }

    private fun nameMessage(text: String): String? = nameIssue(text)?.let {
        getString(form.draft.body.kind.choose(R.string.vehicle_error_name, R.string.vehicle_error_name_motorcycle))
    }

    /** Valida o apelido e pede a gravação. */
    fun submit() {
        val views = binding ?: return
        views.nameField.error = nameMessage(views.nameField.text)
        if (views.nameField.error != null) pointTo(views.nameField, views.root) else form.requestSave()
    }

    private val VehicleBody.labelRes: Int
        get() = when (this) {
            VehicleBody.HATCH -> R.string.vehicle_body_hatch
            VehicleBody.SEDAN -> R.string.vehicle_body_sedan
            VehicleBody.SUV -> R.string.vehicle_body_suv
            VehicleBody.PICKUP -> R.string.vehicle_body_pickup
            VehicleBody.WAGON -> R.string.vehicle_body_wagon
            VehicleBody.MINIVAN -> R.string.vehicle_body_minivan
            VehicleBody.STREET -> R.string.vehicle_body_street
            VehicleBody.SCOOTER -> R.string.vehicle_body_scooter
            VehicleBody.TRAIL -> R.string.vehicle_body_trail
        }

    private companion object {
        const val DRAWING_SEGMENT = 0
        const val PHOTO_SEGMENT = 1
        const val FADE_MILLIS = 150L
        val BODY_COLUMNS = listOf(3, 2, 1)
        val COLOR_COLUMNS = listOf(8, 4)

        /** Do processo: uma thread basta para a prévia. */
        val decoder = Executors.newSingleThreadExecutor()
    }
}
