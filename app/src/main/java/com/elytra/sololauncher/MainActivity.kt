package com.elytra.sololauncher

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserHandle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.elytra.sololauncher.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: AppsRepository
    private lateinit var adapter: AppsAdapter

    private var allApps = listOf<AppInfo>()
    private var launcherAppsService: LauncherApps? = null
    private var launcherCallback: LauncherApps.Callback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = AppsRepository(this)
        launcherAppsService = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

        setupWindowInsets()
        setupRecyclerView()
        setupSearch()
        loadApps()
        setupLauncherCallback()
        setupBackPress()
    }

    private fun setupWindowInsets() {
        val baseTopMargin = (16 * resources.displayMetrics.density).toInt()
        val baseBottomPadding = (16 * resources.displayMetrics.density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navigationBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            binding.searchBarCard.updateLayoutParams<ConstraintLayout.LayoutParams> {
                topMargin = statusBars.top + baseTopMargin
            }
            binding.recyclerViewApps.updatePadding(
                bottom = maxOf(navigationBars.bottom, ime.bottom) + baseBottomPadding
            )
            insets
        }
    }

    private fun setupRecyclerView() {
        adapter = AppsAdapter(
            onClick = { app ->
                hideKeyboard()
                repository.launchApp(app)
                if (binding.etSearch.text?.isNotEmpty() == true) {
                    binding.etSearch.setText("")
                }
            },
            onLongClick = { app ->
                hideKeyboard()
                val bottomSheet = AppOptionsBottomSheet(
                    app = app,
                    repository = repository,
                    onAppInfoClicked = { repository.openAppInfo(it) },
                    onUninstallClicked = { repository.uninstallApp(it) },
                    onShortcutClicked = { targetApp, shortcut ->
                        repository.launchShortcut(targetApp, shortcut)
                    }
                )
                bottomSheet.show(supportFragmentManager, AppOptionsBottomSheet.TAG)
            }
        )

        binding.recyclerViewApps.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewApps.adapter = adapter
    }

    private fun setupSearch() {
        binding.ivSearchIcon.setOnClickListener {
            binding.etSearch.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(binding.etSearch, InputMethodManager.SHOW_IMPLICIT)
        }

        binding.etSearch.addTextChangedListener { text ->
            val query = text?.toString() ?: ""
            binding.btnClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE
            filterAndSubmit(query)
        }

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
            hideKeyboard()
        }

        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val query = binding.etSearch.text?.toString() ?: ""
                val filtered = repository.filterApps(allApps, query)
                if (filtered.isNotEmpty()) {
                    repository.launchApp(filtered[0])
                    binding.etSearch.setText("")
                    hideKeyboard()
                }
                true
            } else {
                false
            }
        }
    }

    private fun loadApps() {
        lifecycleScope.launch(Dispatchers.IO) {
            val apps = repository.loadInstalledApps()
            val currentQuery = binding.etSearch.text?.toString() ?: ""
            val displayed = repository.filterApps(apps, currentQuery)
            withContext(Dispatchers.Main) {
                allApps = apps
                adapter.submitList(displayed)
                binding.tvEmptyState.visibility = if (displayed.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun filterAndSubmit(query: String) {
        lifecycleScope.launch(Dispatchers.Default) {
            val filtered = repository.filterApps(allApps, query)
            withContext(Dispatchers.Main) {
                adapter.submitList(filtered) {
                    if (filtered.isNotEmpty()) {
                        binding.recyclerViewApps.scrollToPosition(0)
                    }
                }
                binding.tvEmptyState.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun setupLauncherCallback() {
        launcherCallback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                loadApps()
            }

            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                loadApps()
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                loadApps()
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>?,
                user: UserHandle,
                replacing: Boolean
            ) {
                loadApps()
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String>?,
                user: UserHandle,
                replacing: Boolean
            ) {
                loadApps()
            }
        }
        launcherAppsService?.registerCallback(launcherCallback!!)
    }

    private fun setupBackPress() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.etSearch.text?.isNotEmpty() == true) {
                    binding.etSearch.setText("")
                    hideKeyboard()
                } else {
                    binding.recyclerViewApps.smoothScrollToPosition(0)
                }
            }
        })
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
        binding.etSearch.clearFocus()
    }

    override fun onResume() {
        super.onResume()
        loadApps()
    }

    override fun onDestroy() {
        super.onDestroy()
        launcherCallback?.let {
            launcherAppsService?.unregisterCallback(it)
        }
    }
}
