package net.rainview.colortweaks.xposed.hooks

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.util.Log
import io.github.libxposed.api.XposedModule
import net.rainview.colortweaks.xposed.DexKitLoader
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Method

object SecurityPermissionHook {
    private const val TAG = "ColorTweaks-SecPerm"

    private val READ_APPS_SIGNATURES = listOf(
        "safe_readapps_whitelist.xml",
        "isCertificateMatchPackage: match for ",
        "read_apps access app : pkg=",
    )

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        apkPath: String,
        isReadAppsWhitelistEnabled: () -> Boolean,
    ) {
        DexKitLoader.withBridge(module, apkPath) { bridge ->
            hookReadAppsWhitelist(module, bridge, classLoader, isReadAppsWhitelistEnabled)
        }
    }

    private fun hookReadAppsWhitelist(
        module: XposedModule,
        bridge: DexKitBridge,
        classLoader: ClassLoader,
        isEnabled: () -> Boolean,
    ) {
        val candidates = bridge.findClass {
            matcher {
                usingStrings(READ_APPS_SIGNATURES)
            }
        }
        if (candidates.isEmpty()) {
            module.log(Log.WARN, TAG, "No ReadAppsPermUtils class matched via DexKit")
            return
        }

        val targetClass = runCatching { candidates.first().getInstance(classLoader) }.getOrNull() ?: return
        module.log(Log.INFO, TAG, "Matched ReadAppsPermUtils class: ${targetClass.name}")

        findMethodBySignature(targetClass, Boolean::class.javaPrimitiveType!!, Context::class.java, PackageInfo::class.java, Int::class.javaPrimitiveType!!)
            ?.let { method ->
                module.hook(method).intercept { chain ->
                    if (!isEnabled()) return@intercept chain.proceed()
                    val pi = chain.getArg(1) as? PackageInfo
                    if (isSystemApp(pi)) chain.proceed() else false
                }
                module.log(Log.INFO, TAG, "Hooked read_apps exemption check: ${method.name}")
            }

        findMethodBySignature(targetClass, Boolean::class.javaPrimitiveType!!, PackageInfo::class.java)
            ?.let { method ->
                module.hook(method).intercept { chain ->
                    if (!isEnabled()) return@intercept chain.proceed()
                    val pi = chain.getArg(0) as? PackageInfo
                    if (isSystemApp(pi)) chain.proceed() else false
                }
                module.log(Log.INFO, TAG, "Hooked read_apps declaration check: ${method.name}")
            }
    }

    private fun isSystemApp(pi: PackageInfo?): Boolean {
        val ai = pi?.applicationInfo ?: return false
        return (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
    }

    private fun findMethodBySignature(
        owner: Class<*>,
        returnType: Class<*>,
        vararg params: Class<*>,
    ): Method? {
        return owner.declaredMethods.firstOrNull { method ->
            method.returnType == returnType && method.parameterTypes.contentEquals(params)
        }?.apply { isAccessible = true }
    }
}
