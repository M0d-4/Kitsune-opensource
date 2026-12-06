package com.topjohnwu.magisk.ui.module

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.topjohnwu.magisk.arch.AsyncLoadViewModel
import com.topjohnwu.magisk.core.AppContext
import com.topjohnwu.magisk.core.Const
import com.topjohnwu.magisk.core.Info
import com.topjohnwu.magisk.core.download.Subject
import com.topjohnwu.magisk.core.model.module.LocalModule
import com.topjohnwu.magisk.core.model.module.OnlineModule
import com.topjohnwu.magisk.core.utils.TextHolder
import com.topjohnwu.magisk.core.utils.asText
import com.topjohnwu.magisk.ui.flash.FlashUtils
import com.topjohnwu.magisk.ui.navigation.Route
import com.topjohnwu.magisk.utils.asFlow
import com.topjohnwu.magisk.view.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import com.topjohnwu.magisk.core.R as CoreR

data class ModuleItem(
    val module: LocalModule,
    val isEnabled: Boolean = module.enable,
    val isRemoved: Boolean = module.remove,
    val showUpdate: Boolean = module.updateInfo != null,
) {
    val showNotice: Boolean
    val showAction: Boolean
    val showWebUI: Boolean
    val noticeText: TextHolder
    val isUpdated = module.updated
    val updateReady get() = module.outdated && !isRemoved && isEnabled

    init {
        val isZygisk = module.isZygisk
        val isRiru = module.isRiru
        val zygiskUnloaded = isZygisk && module.zygiskUnloaded

        showNotice = zygiskUnloaded ||
            (Info.isZygiskEnabled && isRiru) ||
            (!Info.isZygiskAvailable && isZygisk)
        showAction = module.hasAction && !showNotice
        showWebUI = module.hasWebUI && !showNotice
        noticeText =
            when {
                zygiskUnloaded -> CoreR.string.zygisk_module_unloaded.asText()
                isRiru -> CoreR.string.suspend_text_riru.asText(CoreR.string.zygisk.asText())
                else -> CoreR.string.suspend_text_zygisk.asText(CoreR.string.zygisk.asText())
            }
    }
}

@Parcelize
class OnlineModuleSubject(
    override val module: OnlineModule,
    override val autoLaunch: Boolean,
    override val notifyId: Int = Notifications.nextId(),
) : Subject.Module() {
    override fun pendingIntent(context: Context) = FlashUtils.installIntent(context, file, notifyId)
}

class ModuleViewModel : AsyncLoadViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val modules: List<ModuleItem> = emptyList(),
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            Info.isConnected.asFlow().collect {
                startLoading()
            }
        }
    }

    override suspend fun doLoadWork() {
        Info.refreshExternalZygisk()
        // Keep showing the current list while refreshing: loading is only true until the first
        // load finishes, so a refresh doesn't swap the list for a spinner and lose its scroll
        val moduleLoaded = Info.env.isActive &&
            withContext(Dispatchers.IO) { LocalModule.loaded() }
        if (moduleLoaded) {
            val previous = _uiState.value.modules.associateBy { it.module.base.name }
            val modules = withContext(Dispatchers.Default) {
                LocalModule.installed().map { module ->
                    // Keep the update info of the same module version until it is fetched
                    // again, so update buttons don't disappear on every refresh
                    previous[module.base.name]?.module
                        ?.takeIf { it.versionCode == module.versionCode }
                        ?.let {
                            module.updateInfo = it.updateInfo
                            module.outdated = it.outdated
                        }
                    ModuleItem(module)
                }
            }
            _uiState.update { it.copy(loading = false, modules = modules) }
            loadUpdateInfo()
        } else {
            _uiState.update { it.copy(loading = false) }
        }
    }

    private suspend fun loadUpdateInfo() {
        withContext(Dispatchers.IO) {
            _uiState.update { state ->
                state.copy(
                    modules = state.modules.map { item ->
                        if (item.module.fetch()) {
                            item.copy(showUpdate = item.module.updateInfo != null)
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    fun confirmLocalInstall(uri: Uri) {
        navigateTo(Route.Flash(Const.Value.FLASH_ZIP, uri.toString()))
    }

    /** Archives /data/adb/modules into the public Downloads folder. */
    fun backupModules() {
        viewModelScope.launch {
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                .format(java.util.Date())
            val out = "/sdcard/Download/Kitsune-modules-$stamp.tar.gz"
            val ok = withContext(Dispatchers.IO) {
                com.topjohnwu.superuser.Shell
                    .cmd("tar -czf '$out' -C /data/adb modules")
                    .exec().isSuccess
            }
            if (ok) showToast(AppContext.getString(CoreR.string.module_backup_done, out))
            else showToast(CoreR.string.module_backup_failed)
        }
    }

    /** Restores a backup made by [backupModules]; takes effect after a reboot. */
    fun restoreModules(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val tmp = java.io.File(AppContext.cacheDir, "modules-restore.tar.gz")
                    AppContext.contentResolver.openInputStream(uri)!!.use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    tmp.setReadable(true, false)
                    val r = com.topjohnwu.superuser.Shell.cmd(
                        "rm -rf /data/adb/modules_update",
                        "mkdir -p /data/adb/modules_update",
                        "tar -xzf '${tmp.path}' -C /data/adb/modules_update --strip-components=1"
                    ).exec().isSuccess
                    tmp.delete()
                    r
                } catch (e: Exception) {
                    false
                }
            }
            showToast(
                if (ok) CoreR.string.module_restore_done else CoreR.string.module_restore_failed
            )
        }
    }

    fun runAction(dir: String, name: String) {
        navigateTo(Route.Action(dir, name))
    }

    fun toggleEnabled(item: ModuleItem) {
        val newEnabled = !item.isEnabled
        item.module.enable = newEnabled
        _uiState.update { state ->
            state.copy(
                modules = state.modules.map {
                    if (it.module.base.name == item.module.base.name) it.copy(isEnabled = newEnabled) else it
                }
            )
        }
    }

    fun toggleRemove(item: ModuleItem) {
        val newRemoved = !item.isRemoved
        item.module.remove = newRemoved
        _uiState.update { state ->
            state.copy(
                modules = state.modules.map {
                    if (it.module.base.name == item.module.base.name) it.copy(isRemoved = newRemoved) else it
                }
            )
        }
    }
}
