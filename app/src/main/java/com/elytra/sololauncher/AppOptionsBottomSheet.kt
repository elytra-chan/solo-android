package com.elytra.sololauncher

import android.content.pm.ShortcutInfo
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.elytra.sololauncher.databinding.BottomSheetAppOptionsBinding
import com.elytra.sololauncher.databinding.ItemShortcutBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class AppOptionsBottomSheet(
    private val app: AppInfo,
    private val repository: AppsRepository,
    private val onAppInfoClicked: (AppInfo) -> Unit,
    private val onUninstallClicked: (AppInfo) -> Unit,
    private val onShortcutClicked: (AppInfo, ShortcutInfo) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetAppOptionsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAppOptionsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvBottomSheetAppName.text = app.label
        if (app.icon != null) {
            binding.ivBottomSheetAppIcon.setImageDrawable(app.icon)
        }

        // Cargar App Shortcuts
        val shortcuts = repository.getShortcuts(app)
        if (shortcuts.isNotEmpty()) {
            binding.containerShortcuts.removeAllViews()
            for (shortcut in shortcuts) {
                val shortcutBinding = ItemShortcutBinding.inflate(layoutInflater, binding.containerShortcuts, false)
                val label = shortcut.shortLabel?.toString() ?: shortcut.longLabel?.toString() ?: "Atajo"
                shortcutBinding.tvShortcutName.text = label
                try {
                    val iconDrawable = repository.context.packageManager.getShortcutIconDrawable(shortcut, 0)
                    if (iconDrawable != null) {
                        shortcutBinding.ivShortcutIcon.setImageDrawable(iconDrawable)
                    }
                } catch (e: Exception) {
                    // Usar icono por defecto si falla
                }

                shortcutBinding.root.setOnClickListener {
                    dismiss()
                    onShortcutClicked(app, shortcut)
                }
                binding.containerShortcuts.addView(shortcutBinding.root)
            }
            binding.containerShortcuts.visibility = View.VISIBLE
        } else {
            binding.containerShortcuts.visibility = View.GONE
        }

        binding.btnAppInfo.setOnClickListener {
            dismiss()
            onAppInfoClicked(app)
        }

        // Verificar si es app de sistema para ocultar desinstalar opcionalmente o dejar que el sistema decida
        binding.btnUninstall.setOnClickListener {
            dismiss()
            onUninstallClicked(app)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "AppOptionsBottomSheet"
    }
}
