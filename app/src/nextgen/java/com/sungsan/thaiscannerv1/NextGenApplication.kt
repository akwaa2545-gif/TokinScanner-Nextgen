package com.sungsan.thaiscannerv1

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.util.concurrent.Executors

/** This application and its installer permission exist only in the NextGen source set. */
class NextGenApplication : Application() {
    private val worker = Executors.newSingleThreadExecutor()
    private val enrollment = Executors.newSingleThreadExecutor()
    private val client by lazy { ActivationClient(this) }
    private val vault by lazy { DbVault(this) }
    private val status = MutableLiveData(SetupStatus.READY)
    internal val activation: LiveData<SetupStatus> get() = status
    internal val canActivate get() = !setupReady && client.supported && vault.empty()
    private var enrolled = false
    internal var setupReady = false
        private set

    private fun configureDatabase() {
        if (packageName.endsWith(".otalab")) {
            setupReady = true
            return
        }
        try {
            val profile = vault.readProfile()
            setupReady = profile != null
            enrolled = profile?.identity != null
        } catch (failure: Exception) {
            android.util.Log.e("NextGenSetup", "Setup failed: " + failure.javaClass.simpleName)
        }
        android.util.Log.i("NextGenSetup", "Encrypted profile verified: $setupReady")
        if (!setupReady) return
        DbAccess.read = vault::read
        if (BuildConfig.VERSION_CODE in 3..4) {
            val state = getSharedPreferences("setup", MODE_PRIVATE)
            if (state.getInt("checked", 0) != BuildConfig.VERSION_CODE) {
                Thread({
                    if (vault.verifyConnections()) {
                        state.edit().putInt("checked", BuildConfig.VERSION_CODE).apply()
                    }
                }, "database-verification").start()
            }
        }
    }

    internal fun activate(token: String) {
        if (!canActivate || status.value == SetupStatus.CHECKING) return
        if (!Activation.valid(token)) {
            status.value = SetupStatus.INVALID
            return
        }
        status.value = SetupStatus.CHECKING
        enrollment.execute {
            val result = try {
                val profile = client.redeem(token)
                if (Activation.enroll(profile, vault::probe, vault::enroll)) SetupStatus.DONE
                else SetupStatus.DATABASE
            } catch (e: Exception) {
                Log.w("NextGenSetup", "Activation failed: " + e.javaClass.simpleName)
                SetupStatus.FAILED
            }
            Handler(Looper.getMainLooper()).post {
                if (result == SetupStatus.DONE) {
                    DbAccess.read = vault::read
                    setupReady = true
                    enrolled = true
                }
                status.value = result
            }
        }
    }

    private fun report(areaCode: String?) {
        if (!enrolled || !client.supported) return
        val area = when (areaCode) {
            "PD" -> "Production"
            "WH" -> "W/H"
            "QA" -> "QA"
            else -> ""
        }
        enrollment.execute {
            try {
                vault.readProfile()?.identity?.let { client.report(it, area) }
            } catch (failure: Exception) {
                // Best effort, retried at the next Workbench resume without blocking scanning.
                Log.w("NextGenSetup", "Device check-in failed: " + failure.javaClass.simpleName)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        configureDatabase()
        val store = ReleaseStore(this)
        val session = UpdateSession()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, state: Bundle?) {
                if (activity is ScannerActivity && activity !is ActivationActivity) {
                    activity.lifecycle.addObserver(WorkbenchUpdate(activity, store, worker, session))
                }
            }
            override fun onActivityStarted(activity: Activity) = session.started()
            override fun onActivityResumed(activity: Activity) {
                // Includes returning from a successful QR activation.
                if (activity is MainActivity) report(activity.ScanBy)
            }
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) =
                session.stopped(activity.isChangingConfigurations)
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}

internal enum class SetupStatus { READY, INVALID, CHECKING, FAILED, DATABASE, DONE }
