package net.rainview.colortweaks.xposed.hooks

import android.util.Log
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hooks SystemUI's ThemeOverlayController and its ColorOS extension (ThemeOverlayControllerEx)
 * to re-enable AOSP Monet wallpaper color extraction on ColorOS.
 */
object SystemUiHook {
    private const val TAG = "ColorTweaks-SystemUI"
    private const val CLS_THEME_OVERLAY_CONTROLLER = "com.android.systemui.theme.ThemeOverlayController"
    private const val FIELD_IS_MONET_ENABLED = "mIsMonetEnabled"
    private const val FIELD_CONTROLLER_EX = "mThemeOverlayControllerEx"
    private const val METHOD_START = "start"
    private const val METHOD_REEVALUATE_SYSTEM_THEME = "reevaluateSystemTheme"

    private val exHooked = AtomicBoolean(false)

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        isMonetFollowWallpaperEnabled: () -> Boolean,
    ) {
        val controllerCls = runCatching {
            classLoader.loadClass(CLS_THEME_OVERLAY_CONTROLLER)
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to load $CLS_THEME_OVERLAY_CONTROLLER", it)
        }.getOrNull() ?: return

        val monetField = runCatching {
            controllerCls.getDeclaredField(FIELD_IS_MONET_ENABLED).apply {
                isAccessible = true
            }
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to find $FIELD_IS_MONET_ENABLED", it)
        }.getOrNull() ?: return

        val controllerExField = runCatching {
            controllerCls.getDeclaredField(FIELD_CONTROLLER_EX).apply {
                isAccessible = true
            }
        }.onFailure {
            module.log(Log.WARN, TAG, "Failed to find $FIELD_CONTROLLER_EX", it)
        }.getOrNull()

        controllerCls.declaredConstructors.forEach { ctor ->
            runCatching {
                module.hook(ctor).intercept { chain ->
                    val result = chain.proceed()
                    val instance = chain.thisObject
                    if (isMonetFollowWallpaperEnabled()) {
                        enableMonetField(module, monetField, instance)
                    }
                    if (instance != null && controllerExField != null) {
                        runCatching { controllerExField.get(instance) }
                            .getOrNull()
                            ?.let { exInstance ->
                                hookControllerExOnce(module, exInstance.javaClass, isMonetFollowWallpaperEnabled)
                            }
                    }
                    result
                }
            }.onFailure {
                module.log(Log.ERROR, TAG, "Failed to hook ThemeOverlayController constructor", it)
            }
        }

        runCatching {
            val startMethod = controllerCls.getDeclaredMethod(METHOD_START)
            module.hook(startMethod).intercept { chain ->
                val instance = chain.thisObject
                if (isMonetFollowWallpaperEnabled()) {
                    enableMonetField(module, monetField, instance)
                }
                if (instance != null && controllerExField != null) {
                    runCatching { controllerExField.get(instance) }
                        .getOrNull()
                        ?.let { exInstance ->
                            hookControllerExOnce(module, exInstance.javaClass, isMonetFollowWallpaperEnabled)
                        }
                }
                chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked ThemeOverlayController.start()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook ThemeOverlayController.start()", it)
        }

        runCatching {
            val reevaluateMethod = controllerCls.getDeclaredMethod(
                METHOD_REEVALUATE_SYSTEM_THEME,
                Boolean::class.javaPrimitiveType,
            )
            module.hook(reevaluateMethod).intercept { chain ->
                if (isMonetFollowWallpaperEnabled()) {
                    enableMonetField(module, monetField, chain.thisObject)
                }
                chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked ThemeOverlayController.reevaluateSystemTheme()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook ThemeOverlayController.reevaluateSystemTheme()", it)
        }
    }

    private fun hookControllerExOnce(
        module: XposedModule,
        exClass: Class<*>,
        isMonetFollowWallpaperEnabled: () -> Boolean,
    ) {
        if (!exHooked.compareAndSet(false, true)) return

        val targetMethods = setOf("start", "updateCurrentColorsIfNeed", "onUserChanged")
        var hookedCount = 0
        for (method in exClass.declaredMethods) {
            if (method.name !in targetMethods) continue
            if (method.returnType != Boolean::class.javaPrimitiveType) continue
            runCatching {
                module.hook(method).intercept { chain ->
                    if (isMonetFollowWallpaperEnabled()) {
                        return@intercept false
                    }
                    chain.proceed()
                }
                hookedCount++
            }.onFailure {
                module.log(Log.ERROR, TAG, "Failed to hook ${exClass.name}.${method.name}", it)
            }
        }
        module.log(Log.INFO, TAG, "Hooked $hookedCount methods on ${exClass.name}")
    }

    private fun enableMonetField(module: XposedModule, field: Field, instance: Any?) {
        if (instance == null) return
        runCatching {
            if (!field.getBoolean(instance)) {
                field.setBoolean(instance, true)
                module.log(Log.INFO, TAG, "Enabled ThemeOverlayController.mIsMonetEnabled = true")
            }
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to set mIsMonetEnabled", it)
        }
    }
}
