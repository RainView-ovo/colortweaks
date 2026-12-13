package net.rainview.colortweaks.xposed.hooks

import android.util.Log
import io.github.libxposed.api.XposedModule
import net.rainview.colortweaks.xposed.DexKitLoader
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Method

object SogouHook {
    private const val TAG = "ColorTweaks-Sogou"
    private const val KEY_AI_ENTRANCE_ENABLED = "aiwriter_input_entrance_enabled"
    private const val ACTION_AI_WRITER_INPUT = "com.oplus.aiwriter.entrance.action.INPUT"

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        apkPath: String,
        isHideAiWriterEnabled: () -> Boolean,
    ) {
        DexKitLoader.withBridge(module, apkPath) { bridge ->
            hookAiWriterEntrance(module, bridge, classLoader, isHideAiWriterEnabled)
        }
    }

    private fun hookAiWriterEntrance(
        module: XposedModule,
        bridge: DexKitBridge,
        classLoader: ClassLoader,
        isHideAiWriterEnabled: () -> Boolean,
    ) {
        val targetClasses = bridge.findClass {
            matcher {
                usingStrings(KEY_AI_ENTRANCE_ENABLED, ACTION_AI_WRITER_INPUT)
            }
        }

        if (targetClasses.isEmpty()) {
            module.log(Log.WARN, TAG, "No AI writer manager class matched via DexKit")
            return
        }

        for (classData in targetClasses) {
            val clazz = runCatching { classData.getInstance(classLoader) }.getOrNull() ?: continue
            module.log(Log.INFO, TAG, "Matched AI writer class: ${clazz.name}")

            var hookedCount = 0

            val boolMethods = classData.findMethod {
                matcher {
                    paramCount = 0
                    returnType = "boolean"
                }
            }
            for (methodData in boolMethods) {
                val method = runCatching { methodData.getMethodInstance(classLoader) }.getOrNull() ?: continue
                hookBooleanReturnFalse(module, method, isHideAiWriterEnabled)
                hookedCount++
            }

            val intReaderMethods = classData.findMethod {
                matcher {
                    paramCount = 0
                    returnType = "int"
                    usingStrings(KEY_AI_ENTRANCE_ENABLED)
                }
            }
            for (methodData in intReaderMethods) {
                val method = runCatching { methodData.getMethodInstance(classLoader) }.getOrNull() ?: continue
                hookIntReturnZero(module, method, isHideAiWriterEnabled)
                hookedCount++
            }

            module.log(Log.INFO, TAG, "Hooked $hookedCount AI writer method(s) on ${clazz.name}")
        }
    }

    private fun hookBooleanReturnFalse(
        module: XposedModule,
        method: Method,
        isEnabled: () -> Boolean,
    ) {
        module.hook(method).intercept { chain ->
            if (isEnabled()) false else chain.proceed()
        }
    }

    private fun hookIntReturnZero(
        module: XposedModule,
        method: Method,
        isEnabled: () -> Boolean,
    ) {
        module.hook(method).intercept { chain ->
            if (isEnabled()) 0 else chain.proceed()
        }
    }
}
