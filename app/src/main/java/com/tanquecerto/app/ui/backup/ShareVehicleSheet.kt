package com.tanquecerto.app.ui.backup

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.backup.SharedVehicleFiles
import com.tanquecerto.app.data.backup.backupThreads
import com.tanquecerto.app.databinding.BackupShareSheetBinding
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment
import java.io.File

/** Diz o que vai e o que não vai no arquivo antes de a pessoa escolher para quem mandar. */
class ShareVehicleSheet : AppSheetFragment() {
    private val vehicle: Vehicle? by lazy {
        val id = requireArguments().getString(KEY_ID)
        VehicleStore.from(requireContext()).getVehicles().firstOrNull { it.id == id }
    }
    private var binding: BackupShareSheetBinding? = null

    override fun sheetTitle(): CharSequence = getString(R.string.backup_share_title, vehicle?.name.orEmpty())

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = BackupShareSheetBinding.inflate(inflater, parent, false)
        views.shareSend.setOnClickListener { vehicle?.let(::createFile) }
        binding = views
        return views.root
    }

    override fun onResume() {
        super.onResume()
        // O veículo deixou de existir enquanto a gaveta estava fechada em segundo plano.
        if (vehicle == null) dismiss()
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun createFile(vehicle: Vehicle) {
        val views = binding ?: return
        views.shareSend.isBusy = true
        views.shareError.isVisible = false
        val files = SharedVehicleFiles.from(requireContext())
        val activity = requireActivity()
        backupThreads.execute {
            val file = files.create(vehicle)
            // Fechada ou girada nesse meio-tempo, a gaveta não abre nada: basta tocar de novo.
            activity.runOnUiThread { if (binding === views) onCreated(views, file) }
        }
    }

    private fun onCreated(views: BackupShareSheetBinding, file: File?) {
        views.shareSend.isBusy = false
        views.shareError.isVisible = file == null
        if (file != null && isResumed) {
            send(file)
            dismiss()
        }
    }

    private fun send(file: File) {
        val uri = SharedVehicleFiles.uriOf(requireContext(), file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(BACKUP_MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // É pelo clipData que a permissão atravessa o seletor de apps.
        send.clipData = ClipData.newRawUri(file.name, uri)
        startActivity(Intent.createChooser(send, getString(R.string.backup_share_send)))
    }

    companion object {
        private const val TAG = "share_vehicle"
        private const val KEY_ID = "id"

        fun show(manager: FragmentManager, id: String) {
            if (manager.findFragmentByTag(TAG) != null) return
            ShareVehicleSheet().apply { arguments = bundleOf(KEY_ID to id) }.show(manager, TAG)
        }
    }
}
