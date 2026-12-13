package net.rainview.colortweaks.xposed

import android.content.SharedPreferences
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import net.rainview.colortweaks.config.PrefKeys
import net.rainview.colortweaks.xposed.hooks.CodeBookHook
import net.rainview.colortweaks.xposed.hooks.LauncherHook
import net.rainview.colortweaks.xposed.hooks.SecurityPermissionHook
import net.rainview.colortweaks.xposed.hooks.SettingsHook
import net.rainview.colortweaks.xposed.hooks.SogouHook
import net.rainview.colortweaks.xposed.hooks.SystemServerHook
import net.rainview.colortweaks.xposed.hooks.SystemUiHook

class ModuleMain : XposedModule() {

    companion object {
        private const val TAG = "ColorTweaks"

        @Volatile
        var hideSogouAiWriter: Boolean = false
            private set

        @Volatile
        var secReadAppsWhitelist: Boolean = false
            private set

        @Volatile
        var sysDisableAppStartConfirm: Boolean = false
            private set

        @Volatile
        var sysDisableMiniProgramConfirm: Boolean = false
            private set

        @Volatile
        var settingsDefaultShowSystemApps: Boolean = false
            private set

        @Volatile
        var settingsShowAppSize: Boolean = false
            private set

        @Volatile
        var settingsDisableAppWithoutPassword: Boolean = false
            private set

        @Volatile
        var settingsOtaCardMode: Int = PrefKeys.OTA_CARD_MODE_DEFAULT
            private set

        @Volatile
        var settingsSystemUpdateMode: Int = PrefKeys.OTA_CARD_MODE_DEFAULT
            private set

        @Volatile
        var settingsShowModuleEntry: Boolean = false
            private set

        @Volatile
        var codebookInstantSmsCode: Boolean = false
            private set

        @Volatile
        var codebookSmsInputDelayMs: Int = PrefKeys.DEFAULT_CODEBOOK_SMS_INPUT_DELAY_MS
            private set

        @Volatile
        var launcherBlockWidgetClick: Boolean = false
            private set

        @Volatile
        var systemuiMonetFollowWallpaper: Boolean = false
            private set

        @Volatile
        internal var hostRemotePrefs: SharedPreferences? = null
            private set

        @Volatile
        internal var hostFrameworkInfo: Triple<String, String, Int>? = null
            private set
    }

    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        hostFrameworkInfo = Triple(getFrameworkName(), getFrameworkVersion(), getApiVersion())
        log(
            Log.INFO,
            TAG,
            "Module loaded in ${param.processName}, api=${getApiVersion()}, framework=${getFrameworkName()} ${getFrameworkVersion()}",
        )
    }

    override fun onSystemServerStarting(param: SystemServerStartingParam) {
        initRemotePrefs()
        SystemServerHook.init(
            module = this,
            classLoader = param.classLoader,
            isDisableAppStartConfirmEnabled = { sysDisableAppStartConfirm },
            isDisableMiniProgramConfirmEnabled = { sysDisableMiniProgramConfirm },
        )
    }

    override fun onPackageLoaded(param: PackageLoadedParam) {
        if (!param.isFirstPackage) return

        when (param.packageName) {
            PrefKeys.SOGOU_PKG -> {
                initRemotePrefs()
                SogouHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    apkPath = param.applicationInfo.sourceDir,
                    isHideAiWriterEnabled = { hideSogouAiWriter },
                )
            }

            PrefKeys.SECURITY_PERM_PKG -> {
                initRemotePrefs()
                SecurityPermissionHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    apkPath = param.applicationInfo.sourceDir,
                    isReadAppsWhitelistEnabled = { secReadAppsWhitelist },
                )
            }

            PrefKeys.SETTINGS_PKG -> {
                initRemotePrefs()
                SettingsHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    isDefaultShowSystemAppsEnabled = { settingsDefaultShowSystemApps },
                    isShowAppSizeEnabled = { settingsShowAppSize },
                    isDisableAppWithoutPasswordEnabled = { settingsDisableAppWithoutPassword },
                    getOtaCardMode = { settingsOtaCardMode },
                    getSystemUpdateMode = { settingsSystemUpdateMode },
                    isShowModuleEntryEnabled = { settingsShowModuleEntry },
                )
            }

            PrefKeys.CODEBOOK_PKG -> {
                initRemotePrefs()
                CodeBookHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    isInstantSmsCodeEnabled = { codebookInstantSmsCode },
                    getSmsInputDelayMs = { codebookSmsInputDelayMs.toLong() },
                )
            }

            PrefKeys.LAUNCHER_PKG -> {
                initRemotePrefs()
                LauncherHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    isBlockWidgetClickEnabled = { launcherBlockWidgetClick },
                )
            }

            PrefKeys.SYSTEMUI_PKG -> {
                initRemotePrefs()
                SystemUiHook.init(
                    module = this,
                    classLoader = param.defaultClassLoader,
                    isMonetFollowWallpaperEnabled = { systemuiMonetFollowWallpaper },
                )
            }
        }
    }

    private fun initRemotePrefs() {
        runCatching {
            val prefs = getRemotePreferences(PrefKeys.REMOTE_PREFS_NAME)
            hostRemotePrefs = prefs
            hideSogouAiWriter = prefs.getBoolean(PrefKeys.SOGOU_HIDE_AI_WRITER, false)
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
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                when (key) {
                    PrefKeys.SOGOU_HIDE_AI_WRITER -> {
                        hideSogouAiWriter = sp.getBoolean(key, false)
                    }
                    PrefKeys.SEC_READ_APPS_WHITELIST -> {
                        secReadAppsWhitelist = sp.getBoolean(key, false)
                    }
                    PrefKeys.SYS_DISABLE_APP_START_CONFIRM -> {
                        sysDisableAppStartConfirm = sp.getBoolean(key, false)
                    }
                    PrefKeys.SYS_DISABLE_MINI_PROGRAM_CONFIRM -> {
                        sysDisableMiniProgramConfirm = sp.getBoolean(key, false)
                    }
                    PrefKeys.SETTINGS_DEFAULT_SHOW_SYSTEM_APPS -> {
                        settingsDefaultShowSystemApps = sp.getBoolean(key, false)
                    }
                    PrefKeys.SETTINGS_SHOW_APP_SIZE -> {
                        settingsShowAppSize = sp.getBoolean(key, false)
                    }
                    PrefKeys.SETTINGS_DISABLE_APP_WITHOUT_PASSWORD -> {
                        settingsDisableAppWithoutPassword = sp.getBoolean(key, false)
                    }
                    PrefKeys.SETTINGS_OTA_CARD_MODE, PrefKeys.SETTINGS_FORCE_SHOW_OTA_CARD -> {
                        settingsOtaCardMode = PrefKeys.readOtaCardMode(sp)
                    }
                    PrefKeys.SETTINGS_SYSTEM_UPDATE_MODE -> {
                        settingsSystemUpdateMode = sp.getInt(key, PrefKeys.OTA_CARD_MODE_DEFAULT).coerceIn(0, 2)
                    }
                    PrefKeys.SETTINGS_SHOW_MODULE_ENTRY, PrefKeys.SETTINGS_MODULE_ENTRY_MODE -> {
                        settingsShowModuleEntry = PrefKeys.readShowModuleEntry(sp)
                    }
                    PrefKeys.CODEBOOK_INSTANT_SMS_CODE -> {
                        codebookInstantSmsCode = sp.getBoolean(key, false)
                    }
                    PrefKeys.CODEBOOK_SMS_INPUT_DELAY_MS -> {
                        codebookSmsInputDelayMs = sp.getInt(
                            key,
                            PrefKeys.DEFAULT_CODEBOOK_SMS_INPUT_DELAY_MS,
                        ).coerceIn(0, 5000)
                    }
                    PrefKeys.LAUNCHER_BLOCK_WIDGET_CLICK -> {
                        launcherBlockWidgetClick = sp.getBoolean(key, false)
                    }
                    PrefKeys.SYSTEMUI_MONET_FOLLOW_WALLPAPER -> {
                        systemuiMonetFollowWallpaper = sp.getBoolean(key, false)
                    }
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            prefListener = listener
        }.onFailure {
            log(Log.ERROR, TAG, "Failed to initialize remote preferences", it)
        }
    }
}
