package com.padexplorer.app.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import com.padexplorer.app.BuildConfig
import com.padexplorer.app.core.model.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/**
 * Manages Shizuku binder lifecycle, permission requests, UserService binding/reconnection,
 * and Xiaomi/HyperOS compatibility notes.
 */
class ShizukuManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(
        ShizukuStatus(
            isInstalled = isShizukuInstalled(),
            compatibilityNote = buildCompatibilityNote()
        )
    )
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var fileService: IFileExplorerService? = null

    @Volatile
    private var isBindingInProgress = false

    @Volatile
    private var lastConnectedMillis: Long? = null

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext, ShizukuFileService::class.java)
        )
            .daemon(false)
            .processNameSuffix("file_explorer_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBindingInProgress = false
            if (service == null || !service.pingBinder()) {
                fileService = null
                refreshStatus()
                return
            }
            val stub = IFileExplorerService.Stub.asInterface(service)
            fileService = stub
            lastConnectedMillis = System.currentTimeMillis()
            scope.launch {
                val uid = try {
                    stub.uid
                } catch (_: Exception) {
                    null
                }
                _status.update { current ->
                    current.copy(
                        isInstalled = true,
                        isRunning = true,
                        isPermissionGranted = true,
                        isUserServiceBound = true,
                        backendUid = uid,
                        lastConnectedMillis = lastConnectedMillis,
                        compatibilityNote = buildCompatibilityNote()
                    )
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBindingInProgress = false
            fileService = null
            _status.update { current ->
                current.copy(
                    isUserServiceBound = false,
                    backendUid = null
                )
            }
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (hasPermission()) {
            bindService()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        isBindingInProgress = false
        fileService = null
        _status.update { current ->
            current.copy(
                isRunning = false,
                isUserServiceBound = false,
                backendUid = null
            )
        }
        refreshStatus()
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE_SHIZUKU_PERMISSION) {
                val granted = grantResult == PackageManager.PERMISSION_GRANTED
                refreshStatus()
                if (granted) {
                    bindService()
                }
            }
        }

    init {
        try {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        } catch (_: Exception) {
            // Safe guard if Shizuku static init fails on unsupported environments
        }
        refreshStatus()
    }

    fun refreshStatus() {
        val installed = isShizukuInstalled()
        val running = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        val granted = if (running) hasPermission() else false
        val currentService = fileService
        val bound = running && currentService != null && try {
            currentService.asBinder().pingBinder()
        } catch (_: Exception) {
            false
        }
        if (!bound) {
            fileService = null
        }

        _status.update { prev ->
            prev.copy(
                isInstalled = installed,
                isRunning = running,
                isPermissionGranted = granted,
                isUserServiceBound = bound,
                backendUid = if (bound) prev.backendUid else null,
                lastConnectedMillis = lastConnectedMillis ?: prev.lastConnectedMillis,
                compatibilityNote = buildCompatibilityNote()
            )
        }
    }

    fun requestPermission() {
        val running = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        if (!running) {
            refreshStatus()
            return
        }
        if (hasPermission()) {
            refreshStatus()
            bindService()
            return
        }
        try {
            if (!Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU_PERMISSION)
            }
        } catch (_: Exception) {
            refreshStatus()
        }
    }

    fun bindService() {
        val running = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        if (!running || !hasPermission()) {
            refreshStatus()
            return
        }
        val existing = fileService
        if (existing != null && existing.asBinder().pingBinder()) {
            return
        }
        if (isBindingInProgress) return

        isBindingInProgress = true
        try {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        } catch (_: Exception) {
            isBindingInProgress = false
            refreshStatus()
        }
    }

    fun unbindService() {
        isBindingInProgress = false
        fileService = null
        try {
            if (Shizuku.pingBinder()) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
        } catch (_: Exception) {
            // Ignore unbind errors if binder is already dead
        }
        _status.update { current ->
            current.copy(
                isUserServiceBound = false,
                backendUid = null
            )
        }
    }

    fun getService(): IFileExplorerService? {
        val service = fileService ?: return null
        return try {
            if (Shizuku.pingBinder() && service.asBinder().pingBinder()) {
                service
            } else {
                fileService = null
                refreshStatus()
                null
            }
        } catch (_: Exception) {
            fileService = null
            refreshStatus()
            null
        }
    }

    suspend fun awaitService(timeoutMs: Long = 3000L): IFileExplorerService? {
        getService()?.let { return it }
        refreshStatus()
        val snap = _status.value
        if (!snap.isRunning || !snap.isPermissionGranted) return null

        bindService()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            getService()?.let { return it }
            delay(100L)
        }
        return getService()
    }

    fun release() {
        unbindService()
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (_: Exception) {
        }
    }

    private fun hasPermission(): Boolean {
        return try {
            if (Shizuku.isPreV11()) {
                false
            } else {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isShizukuInstalled(): Boolean {
        return try {
            appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE_NAME, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun buildCompatibilityNote(): String {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val isXiaomi = manufacturer.contains("xiaomi") ||
            brand.contains("xiaomi") ||
            brand.contains("redmi") ||
            brand.contains("poco")
        return if (isXiaomi) {
            "Xiaomi / HyperOS / MIUI detected: Enable both 'USB debugging' and 'USB debugging (Security settings)' in Developer Options, and disable MIUI/HyperOS permission restrictions if Shizuku fails to bind."
        } else {
            ""
        }
    }

    companion object {
        const val SHIZUKU_PACKAGE_NAME = "moe.shizuku.privileged.api"
        const val REQUEST_CODE_SHIZUKU_PERMISSION = 1001
    }
}
