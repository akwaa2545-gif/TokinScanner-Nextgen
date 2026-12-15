package com.sungsan.thaiscannerv1

import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executor

/** Keep activation separate from automatic update prompts. */
internal class WorkbenchUpdate(
    private val activity: ScannerActivity,
    private val store: ReleaseStore,
    private val worker: Executor,
    private val session: UpdateSession,
) : DefaultLifecycleObserver {
    private val ui = Handler(Looper.getMainLooper())
    private val menu = activity is MainActivity
    private val automatic = autoCheck(activity.packageName == REGULAR, menu)
    private var idle: WorkbenchIdle? = null
    private val content by lazy { activity.findViewById<View>(R.id.main) }
    private var blocker: Dialog? = null
    private var locked = false
    private var waitingForSetup = false
    private var previousFocus: View? = null
    private val screen by lazy {
        val parent = activity.findViewById<ViewGroup>(android.R.id.content)
        activity.layoutInflater.inflate(R.layout.nextgen_update, parent, false).also {
            // Remain behind the existing startup animation until it finishes.
            ViewCompat.setOnApplyWindowInsetsListener(it) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
            if (menu) parent.addView(it, 0)
        }
    }
    private val title by lazy { screen.findViewById<TextView>(R.id.update_title) }
    private val detail by lazy { screen.findViewById<TextView>(R.id.update_detail) }
    private val bar by lazy { screen.findViewById<ProgressBar>(R.id.update_progress) }
    private val button by lazy { screen.findViewById<Button>(R.id.update_action) }
    private val later by lazy { screen.findViewById<Button>(R.id.update_later) }
    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            // Only an explicit Later tap defers the update.
            activity.moveTaskToBack(true)
        }
    }
    private val statusRow by lazy {
        val exit = activity.findViewById<View>(R.id.workbench_options_exit)
        val parent = exit.parent as ViewGroup
        activity.layoutInflater.inflate(R.layout.nextgen_status, parent, false).also { row ->
            row.findViewById<TextView>(R.id.update_build).text =
                activity.getString(R.string.ota_build, store.installed)
            row.setOnClickListener {
                if (active && !locked) {
                    ui.removeCallbacksAndMessages(null)
                    checkRelease(manual = true)
                }
            }
            parent.addView(row, parent.indexOfChild(exit))
        }
    }
    private var active = false
    private var generation = 0
    private var returningFrom: External? = null
    private var ready: Release? = null
    private enum class External { SETTINGS, INSTALLER }

    override fun onCreate(owner: LifecycleOwner) {
        activity.onBackPressedDispatcher.addCallback(owner, back)
    }

    private fun renderStatus() {
        val current = store.status == UpdateStatus.CURRENT
        val color = activity.getColor(if (current) R.color.ota_current else R.color.workbench_exit)
        val value = when (store.status) {
            UpdateStatus.CURRENT -> R.string.ota_current
            UpdateStatus.UNKNOWN -> R.string.ota_unknown
            UpdateStatus.REQUIRED -> R.string.ota_required
        }
        statusRow.findViewById<TextView>(R.id.update_status).apply {
            setText(value)
            setTextColor(color)
        }
        statusRow.findViewById<ImageView>(R.id.update_status_icon).apply {
            setImageResource(if (current) R.drawable.ic_check_circle_outline else R.drawable.ic_info_outline)
            setColorFilter(color)
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        active = true
        val app = activity.application as NextGenApplication
        if (!app.setupReady) {
            waitingForSetup = true
            lock()
            if (menu && app.canActivate) {
                show(R.string.db_setup_title, activity.getString(R.string.activate_help), R.string.activate_open) {
                    activity.startActivity(Intent(activity, ActivationActivity::class.java))
                }
                later.isVisible = false
                later.setOnClickListener(null)
            } else {
                show(R.string.db_setup_title, activity.getString(R.string.db_setup_help))
            }
            bar.isVisible = false
            return
        }
        // Returning from QR activation is a fresh Workbench, not an interrupted update.
        if (waitingForSetup) {
            waitingForSetup = false
            unlock()
        }
        // Even a restored scan with a pending release must retain access to Save.
        if (automatic == AutoCheck.NEVER) return
        val previous = returningFrom
        returningFrom = null
        val release = ready
        if (previous != null && release != null && store.apk.isFile) {
            if (previous == External.SETTINGS) prepare(release)
            else offerInstall(release, auto = false)
        } else if (!locked && automatic == AutoCheck.IDLE) {
            renderStatus()
            watchWorkbench()
        } else if (locked || store.needsResumeCheck(menu)) {
            checkRelease()
        }
    }

    private fun watchWorkbench() {
        if (automatic != AutoCheck.IDLE || !active || locked || !session.shouldCheck(false)) return
        val watch = idle ?: WorkbenchIdle(
            activity.window, activity.findViewById(R.id.workbench_pane), ui, ::checkWhenIdle
        ).also { idle = it }
        watch.start()
    }

    private fun checkWhenIdle() {
        val watch = idle ?: return
        if (!active || locked || !session.shouldCheck(false) || !watch.ready()) return
        val ticket = ++generation
        worker.execute {
            val release = try {
                store.check()
            } catch (e: Exception) {
                Log.w(ReleaseStore.TAG, "Idle check failed: " + e.javaClass.simpleName)
                null
            }
            post(ticket) {
                // Touch, navigation or a dialog can arrive during the HTTPS request.
                if (locked || !session.shouldCheck(false) || !watch.ready()) return@post
                renderStatus()
                if (release == null) {
                    watch.restart()
                } else {
                    lock()
                    prepare(release, auto = false)
                }
            }
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        // The installer can replace our process before a translucent window triggers onStop.
        if (returningFrom == External.INSTALLER) activity.releaseReaderForInstall()
        active = false
        idle?.stop()
        generation++
        ui.removeCallbacksAndMessages(null)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        blocker?.dismiss()
        blocker = null
    }

    private fun lock() {
        if (locked) return
        idle?.stop()
        locked = true
        back.isEnabled = true
        previousFocus = activity.currentFocus
        content.visibility = View.INVISIBLE
        KeyenceScanner.allowReading(false)
        screen.isVisible = true
        if (!menu) {
            // Cover any existing workflow dialog and retain the underlying activity state.
            blocker = blocker ?: Dialog(activity, android.R.style.Theme_DeviceDefault_Light_NoActionBar).apply {
                setContentView(screen)
                setCancelable(false)
            }
            blocker?.show()
        }
    }

    private fun unlock() {
        if (!locked) return
        locked = false
        back.isEnabled = false
        blocker?.dismiss()
        screen.isVisible = false
        content.isVisible = true
        previousFocus?.takeIf { it.isShown }?.requestFocus()
        previousFocus = null
    }

    private fun checkRelease(manual: Boolean = false) {
        if (!session.shouldCheck(manual)) {
            if (menu) renderStatus()
            unlock()
            return
        }
        ready = null
        // Block navigation while checking so a workflow cannot open during a release change.
        lock()
        show(R.string.ota_check, activity.getString(R.string.ota_build, store.installed))
        val ticket = ++generation
        worker.execute {
            try {
                val release = store.check(manual)
                post(ticket) {
                    if (release == null) {
                        if (menu) renderStatus()
                        unlock()
                        if (automatic == AutoCheck.IDLE) {
                            watchWorkbench()
                        } else if (pollForNewReleases(menu)) {
                            ui.postDelayed({ if (active) checkRelease() }, store.delayUntilCheck())
                        }
                    } else {
                        prepare(release, auto = false)
                    }
                }
            } catch (e: Exception) {
                failed(ticket, e)
            }
        }
    }

    private fun prepare(release: Release, auto: Boolean = true) {
        val ticket = ++generation
        show(R.string.ota_required, version(release))
        worker.execute {
            try {
                store.prepare(release) { percent ->
                    post(ticket) {
                        bar.isIndeterminate = false
                        bar.progress = percent
                        detail.text = activity.getString(R.string.ota_downloading, percent)
                    }
                }
                post(ticket) {
                    ready = release
                    offerInstall(release, auto)
                }
            } catch (e: Exception) {
                failed(ticket, e)
            }
        }
    }

    private fun offerInstall(release: Release, auto: Boolean) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            show(R.string.ota_required, activity.getString(R.string.ota_permission), R.string.ota_allow) {
                val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.fromParts("package", activity.packageName, null))
                open(settings, External.SETTINGS)
            }
            return
        }
        show(R.string.ota_required, version(release), R.string.ota_install) { prepare(release) }
        if (!auto) return
        try {
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".updates", store.apk)
            val install = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            @Suppress("DEPRECATION")
            val installer = activity.packageManager.queryIntentActivities(install,
                PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY)
                .firstOrNull()?.activityInfo ?: throw IllegalStateException("Installer unavailable")
            install.setClassName(installer.packageName, installer.name)
            open(install, External.INSTALLER)
        } catch (e: RuntimeException) {
            failed(generation, e)
        }
    }

    private fun open(intent: Intent, target: External) {
        returningFrom = target
        try {
            activity.startActivity(intent)
        } catch (e: RuntimeException) {
            returningFrom = null
            failed(generation, e)
        }
    }

    private fun version(release: Release) =
        activity.getString(R.string.ota_version, store.installed, release.code)

    private fun show(heading: Int, message: String, action: Int = 0, onClick: () -> Unit = {}) {
        title.setText(heading)
        detail.text = message
        bar.isVisible = action == 0
        bar.isIndeterminate = true
        button.isVisible = action != 0
        later.isVisible = action != 0
        later.setOnClickListener { if (active && locked) deferUpdate() }
        if (action != 0) {
            button.setText(action)
            button.setOnClickListener { if (active) onClick() }
        }
    }

    private fun deferUpdate() {
        session.defer()
        generation++
        ui.removeCallbacksAndMessages(null)
        ready = null
        returningFrom = null
        unlock()
        if (menu) {
            renderStatus()
            activity.findViewById<View>(R.id.workbench_tab).performClick()
        }
    }

    private fun post(ticket: Int, block: () -> Unit) {
        ui.post { if (active && ticket == generation && !activity.isFinishing) block() }
    }

    private fun failed(ticket: Int, error: Exception) {
        Log.w(ReleaseStore.TAG, "Update blocked: " + error.javaClass.simpleName)
        post(ticket) {
            lock()
            show(R.string.ota_error, activity.getString(R.string.ota_help), R.string.ota_retry) {
                checkRelease(manual = true)
            }
        }
    }
}
