package net.rainview.colortweaks.config

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import net.rainview.colortweaks.BuildConfig
import net.rainview.colortweaks.xposed.ModuleMain
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object PrefKeys {
    const val REMOTE_PREFS_NAME = "colortweaks_prefs"
    const val UI_PREFS_NAME = "colortweaks_ui"

    const val SOGOU_PKG = "com.sohu.inputmethod.sogouoem"
    const val SOGOU_HIDE_AI_WRITER = "sogou_hide_ai_writer"

    const val SECURITY_PERM_PKG = "com.oplus.securitypermission"
    const val SEC_READ_APPS_WHITELIST = "sec_read_apps_whitelist"

    const val SYSTEM_FRAMEWORK_PKG = "android"
    const val SYS_DISABLE_APP_START_CONFIRM = "sys_disable_app_start_confirm"
    const val SYS_DISABLE_MINI_PROGRAM_CONFIRM = "sys_disable_mini_program_confirm"

    const val CODEBOOK_PKG = "com.coloros.codebook"
    const val CODEBOOK_INSTANT_SMS_CODE = "codebook_instant_sms_code"
    const val CODEBOOK_SMS_INPUT_DELAY_MS = "codebook_sms_input_delay_ms"
    const val DEFAULT_CODEBOOK_SMS_INPUT_DELAY_MS = 150

    const val LAUNCHER_PKG = "com.android.launcher"
    const val LAUNCHER_BLOCK_WIDGET_CLICK = "launcher_block_widget_click"

    const val SYSTEMUI_PKG = "com.android.systemui"
    const val SYSTEMUI_MONET_FOLLOW_WALLPAPER = "systemui_monet_follow_wallpaper"

    const val SETTINGS_PKG = "com.android.settings"
    const val SETTINGS_DEFAULT_SHOW_SYSTEM_APPS = "settings_default_show_system_apps"
    const val SETTINGS_SHOW_APP_SIZE = "settings_show_app_size"
    const val SETTINGS_DISABLE_APP_WITHOUT_PASSWORD = "settings_disable_app_without_password"
    const val SETTINGS_FORCE_SHOW_OTA_CARD = "settings_force_show_ota_card"
    const val SETTINGS_OTA_CARD_MODE = "settings_ota_card_mode"
    const val SETTINGS_SYSTEM_UPDATE_MODE = "settings_system_update_mode"
    const val SETTINGS_MODULE_ENTRY_MODE = "settings_module_entry_mode"
    const val SETTINGS_SHOW_MODULE_ENTRY = "settings_show_module_entry"

    const val OTA_CARD_MODE_DEFAULT = 0
    const val OTA_CARD_MODE_FORCE_SHOW = 1
    const val OTA_CARD_MODE_FORCE_HIDE = 2

    fun readShowModuleEntry(prefs: SharedPreferences): Boolean {
        if (prefs.contains(SETTINGS_SHOW_MODULE_ENTRY)) {
            return prefs.getBoolean(SETTINGS_SHOW_MODULE_ENTRY, false)
        }
        return prefs.getInt(SETTINGS_MODULE_ENTRY_MODE, 0) == 1
    }

    fun readOtaCardMode(prefs: SharedPreferences): Int {
        if (prefs.contains(SETTINGS_OTA_CARD_MODE)) {
            return prefs.getInt(SETTINGS_OTA_CARD_MODE, OTA_CARD_MODE_DEFAULT).coerceIn(0, 2)
        }
        return if (prefs.getBoolean(SETTINGS_FORCE_SHOW_OTA_CARD, false)) {
            OTA_CARD_MODE_FORCE_SHOW
        } else {
            OTA_CARD_MODE_DEFAULT
        }
    }

    const val UI_COLOR_MODE = "ui_color_mode"
}

object XposedBridgeState {
    private const val TAG = "ColorTweaks"
    private val registered = AtomicBoolean(false)
    private val serviceLatch = CountDownLatch(1)

    @Volatile
    private var appContext: Context? = null

    var isEmbeddedHost by mutableStateOf(false)
        private set

    var service by mutableStateOf<XposedService?>(null)
        private set

    var hostFrameworkInfo by mutableStateOf<Triple<String, String, Int>?>(null)
        private set

    var activeScopes by mutableStateOf<Set<String>?>(null)
        private set

    var remotePrefs by mutableStateOf<SharedPreferences?>(null)
        private set

    var sogouHideAiWriter by mutableStateOf(false)
        private set

    var secReadAppsWhitelist by mutableStateOf(false)
        private set

    var sysDisableAppStartConfirm by mutableStateOf(false)
        private set

    var sysDisableMiniProgramConfirm by mutableStateOf(false)
        private set

    var settingsDefaultShowSystemApps by mutableStateOf(false)
        private set

    var settingsShowAppSize by mutableStateOf(false)
        private set

    var settingsDisableAppWithoutPassword by mutableStateOf(false)
        private set

    var settingsOtaCardMode by mutableIntStateOf(PrefKeys.OTA_CARD_MODE_DEFAULT)
        private set

    var settingsSystemUpdateMode by mutableIntStateOf(PrefKeys.OTA_CARD_MODE_DEFAULT)
        private set

    var settingsShowModuleEntry by mutableStateOf(false)
        private set

    var codebookInstantSmsCode by mutableStateOf(false)
        private set

    var codebookSmsInputDelayMs by mutableIntStateOf(PrefKeys.DEFAULT_CODEBOOK_SMS_INPUT_DELAY_MS)
        private set

    var launcherBlockWidgetClick by mutableStateOf(false)
        private set

    var systemuiMonetFollowWallpaper by mutableStateOf(false)
        private set

    fun init(context: Context? = null) {
        if (context != null) {
            appContext = context.applicationContext ?: context
            if (context.packageName != BuildConfig.APPLICATION_ID) {
                isEmbeddedHost = true
                hostFrameworkInfo = ModuleMain.hostFrameworkInfo
                val hostPrefs = ModuleMain.hostRemotePrefs
                if (hostPrefs != null) {
                    remotePrefs = hostPrefs
                    loadFromPrefs(hostPrefs)
                }
                return
            }
        }
        if (!registered.compareAndSet(false, true)) return
        try {
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(boundService: XposedService) {
                    Log.i(TAG, "Bound XposedService: ${boundService.frameworkName} ${boundService.frameworkVersion} API ${boundService.apiVersion}")
                    service = boundService
                    hostFrameworkInfo = Triple(
                        boundService.frameworkName,
                        boundService.frameworkVersion,
                        boundService.apiVersion,
                    )
                    activeScopes = runCatching { boundService.scope.toSet() }.getOrNull()
                    runCatching {
                        val prefs = boundService.getRemotePreferences(PrefKeys.REMOTE_PREFS_NAME)
                        remotePrefs = prefs
                        loadFromPrefs(prefs)
                    }.onFailure {
                        Log.e(TAG, "Failed to get remote preferences", it)
                    }
                    serviceLatch.countDown()
                }

                override fun onServiceDied(diedService: XposedService) {
                    if (service == diedService) {
                        service = null
                        activeScopes = null
                        remotePrefs = null
                    }
                }
            })
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to register XposedServiceHelper listener", t)
        }
    }

    fun refreshActiveScopes() {
        val currentService = service ?: return
        runCatching { currentService.scope.toSet() }
            .onSuccess { activeScopes = it }
    }

    internal fun awaitRemotePrefs(timeoutMs: Long = 1500L): SharedPreferences? {
        remotePrefs?.let { return it }
        runCatching { serviceLatch.await(timeoutMs, TimeUnit.MILLISECONDS) }
        return remotePrefs
    }

    private fun loadFromPrefs(prefs: SharedPreferences) {
        sogouHideAiWriter = prefs.getBoolean(PrefKeys.SOGOU_HIDE_AI_WRITER, false)
        secReadAppsWhitelist = prefs.getBoolean(PrefKeys.SEC_READ_APPS_WHITELIST, false)
        sysDisableAppStartConfirm = prefs.getBoolean(PrefKeys.SYS_DISABLE_APP_START_CONFIRM, false)
        sysDisableMiniProgramConfirm = prefs.getBoolean(PrefKeys.SYS_DISABLE_MINI_PROGRAM_CONFIRM, false)
        settingsDefaultShowSystemApps = prefs.getBoolean(PrefKeys.SETTINGS_DEFAULT_SHOW_SYSTEM_APPS, false)
        settingsShowAppSize = prefs.getBoolean(PrefKeys.SETTINGS_SHOW_APP_SIZE, false)
        settingsDisableAppWithoutPassword = prefs.getBoolean(
            PrefKeys.SETTINGS_DISABLE_APP_WITHOUT_PASSWORD,
            false,
        )
        settingsOtaCardMode = PrefKeys.readOtaCardMode(prefs)
        settingsSystemUpdateMode = prefs.getInt(
            PrefKeys.SETTINGS_SYSTEM_UPDATE_MODE,
            PrefKeys.OTA_CARD_MODE_DEFAULT,
        ).coerceIn(0, 2)
        settingsShowModuleEntry = PrefKeys.readShowModuleEntry(prefs)
        codebookInstantSmsCode = prefs.getBoolean(PrefKeys.CODEBOOK_INSTANT_SMS_CODE, false)
        codebookSmsInputDelayMs = prefs.getInt(
            PrefKeys.CODEBOOK_SMS_INPUT_DELAY_MS,
            PrefKeys.DEFAULT_CODEBOOK_SMS_INPUT_DELAY_MS,
        ).coerceIn(0, 5000)
        launcherBlockWidgetClick = prefs.getBoolean(PrefKeys.LAUNCHER_BLOCK_WIDGET_CLICK, false)
        systemuiMonetFollowWallpaper = prefs.getBoolean(PrefKeys.SYSTEMUI_MONET_FOLLOW_WALLPAPER, false)
    }

    fun setSogouHideAiWriter(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SOGOU_HIDE_AI_WRITER, enabled) { sogouHideAiWriter = it }

    fun setSecReadAppsWhitelist(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SEC_READ_APPS_WHITELIST, enabled) { secReadAppsWhitelist = it }

    fun setSysDisableAppStartConfirm(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SYS_DISABLE_APP_START_CONFIRM, enabled) { sysDisableAppStartConfirm = it }

    fun setSysDisableMiniProgramConfirm(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SYS_DISABLE_MINI_PROGRAM_CONFIRM, enabled) { sysDisableMiniProgramConfirm = it }

    fun setSettingsDefaultShowSystemApps(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SETTINGS_DEFAULT_SHOW_SYSTEM_APPS, enabled) { settingsDefaultShowSystemApps = it }

    fun setSettingsShowAppSize(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SETTINGS_SHOW_APP_SIZE, enabled) { settingsShowAppSize = it }

    fun setSettingsDisableAppWithoutPassword(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SETTINGS_DISABLE_APP_WITHOUT_PASSWORD, enabled) {
            settingsDisableAppWithoutPassword = it
        }

    fun setSettingsOtaCardMode(mode: Int): Boolean =
        updateRemoteInt(PrefKeys.SETTINGS_OTA_CARD_MODE, mode.coerceIn(0, 2)) {
            settingsOtaCardMode = it
        }

    fun setSettingsSystemUpdateMode(mode: Int): Boolean =
        updateRemoteInt(PrefKeys.SETTINGS_SYSTEM_UPDATE_MODE, mode.coerceIn(0, 2)) {
            settingsSystemUpdateMode = it
        }

    fun setSettingsShowModuleEntry(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SETTINGS_SHOW_MODULE_ENTRY, enabled) {
            settingsShowModuleEntry = it
        }

    fun setCodebookInstantSmsCode(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.CODEBOOK_INSTANT_SMS_CODE, enabled) {
            codebookInstantSmsCode = it
        }

    fun setCodebookSmsInputDelayMs(delayMs: Int): Boolean =
        updateRemoteInt(PrefKeys.CODEBOOK_SMS_INPUT_DELAY_MS, delayMs.coerceIn(0, 5000)) {
            codebookSmsInputDelayMs = it
        }

    fun setLauncherBlockWidgetClick(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.LAUNCHER_BLOCK_WIDGET_CLICK, enabled) {
            launcherBlockWidgetClick = it
        }

    fun setSystemuiMonetFollowWallpaper(enabled: Boolean): Boolean =
        updateRemoteBool(PrefKeys.SYSTEMUI_MONET_FOLLOW_WALLPAPER, enabled) {
            systemuiMonetFollowWallpaper = it
        }

    private inline fun updateRemoteInt(key: String, value: Int, assign: (Int) -> Unit): Boolean {
        if (isEmbeddedHost) {
            val ctx = appContext ?: return false
            val ok = runCatching {
                val args = Bundle().apply { putInt(ModulePrefsProvider.KEY_VALUE, value) }
                ctx.contentResolver.call(
                    ModulePrefsProvider.CONTENT_URI,
                    ModulePrefsProvider.METHOD_PUT_INT,
                    key,
                    args,
                )?.getBoolean(ModulePrefsProvider.KEY_OK, false) == true
            }.getOrDefault(false)
            if (ok) assign(value)
            return ok
        }
        val prefs = remotePrefs ?: return false
        prefs.edit().putInt(key, value).apply()
        assign(value)
        return true
    }

    private inline fun updateRemoteBool(key: String, value: Boolean, assign: (Boolean) -> Unit): Boolean {
        if (isEmbeddedHost) {
            val ctx = appContext ?: return false
            val ok = runCatching {
                val args = Bundle().apply { putBoolean(ModulePrefsProvider.KEY_VALUE, value) }
                ctx.contentResolver.call(
                    ModulePrefsProvider.CONTENT_URI,
                    ModulePrefsProvider.METHOD_PUT_BOOL,
                    key,
                    args,
                )?.getBoolean(ModulePrefsProvider.KEY_OK, false) == true
            }.getOrDefault(false)
            if (ok) assign(value)
            return ok
        }
        val prefs = remotePrefs ?: return false
        prefs.edit().putBoolean(key, value).apply()
        assign(value)
        return true
    }
}

class UiSettingsState(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PrefKeys.UI_PREFS_NAME, Context.MODE_PRIVATE)

    var colorModeIndex by mutableIntStateOf(
        prefs.getInt(PrefKeys.UI_COLOR_MODE, 0).coerceIn(0, 2),
    )
        private set

    fun updateColorMode(index: Int) {
        val safeIndex = index.coerceIn(0, 2)
        colorModeIndex = safeIndex
        prefs.edit().putInt(PrefKeys.UI_COLOR_MODE, safeIndex).apply()
    }

    val colorSchemeMode: ColorSchemeMode
        get() = when (colorModeIndex) {
            1 -> ColorSchemeMode.Light
            2 -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.System
        }
}
