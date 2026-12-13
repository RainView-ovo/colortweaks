package net.rainview.colortweaks.xposed.hooks

import android.util.Log
import io.github.libxposed.api.XposedModule

object SystemServerHook {
    private const val TAG = "ColorTweaks-Sys"
    private const val CLS_ACTIVITY_START_CONTROLLER =
        "com.android.server.am.OplusActivityStartController"
    private const val CLS_SECURITY_PERMISSION_MANAGER =
        "com.android.server.am.OplusSecurityPermissionManager"

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        isDisableAppStartConfirmEnabled: () -> Boolean,
        isDisableMiniProgramConfirmEnabled: () -> Boolean,
    ) {
        runCatching {
            val clazz = classLoader.loadClass(CLS_ACTIVITY_START_CONTROLLER)
            val method = clazz.getDeclaredMethod("isInterceptActivityStart")
            module.hook(method).intercept { chain ->
                if (isDisableAppStartConfirmEnabled()) false else chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked $CLS_ACTIVITY_START_CONTROLLER.isInterceptActivityStart()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $CLS_ACTIVITY_START_CONTROLLER", it)
        }

        runCatching {
            val clazz = classLoader.loadClass(CLS_SECURITY_PERMISSION_MANAGER)
            val method = clazz.getDeclaredMethod("isMiniProgramFeatureEnabled")
            module.hook(method).intercept { chain ->
                if (isDisableMiniProgramConfirmEnabled()) false else chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked $CLS_SECURITY_PERMISSION_MANAGER.isMiniProgramFeatureEnabled()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $CLS_SECURITY_PERMISSION_MANAGER", it)
        }
    }
}
