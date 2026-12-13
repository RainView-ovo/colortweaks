package net.rainview.colortweaks.xposed.hooks

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.libxposed.api.XposedModule
import net.rainview.colortweaks.MainActivity
import java.util.concurrent.atomic.AtomicBoolean

object EmbeddedActivityHost {
    private const val TAG = "ColorTweaks-Embed"
    private const val SETTINGS_PKG = "com.android.settings"
    private const val STUB_ACTIVITY_CLASS = "com.android.settings.SubSettings"
    const val EXTRA_EMBEDDED_ACTIVITY = "colortweaks_embedded_target"

    private val initialized = AtomicBoolean(false)

    fun init(module: XposedModule) {
        if (!initialized.compareAndSet(false, true)) return

        runCatching {
            val newActivityMethod = Instrumentation::class.java.getDeclaredMethod(
                "newActivity",
                ClassLoader::class.java,
                String::class.java,
                Intent::class.java,
            )
            module.hook(newActivityMethod).intercept { chain ->
                val intent = chain.args[2] as? Intent
                val targetName = intent?.getStringExtra(EXTRA_EMBEDDED_ACTIVITY)
                if (targetName == MainActivity::class.java.name) {
                    runCatching {
                        return@intercept MainActivity::class.java
                            .getDeclaredConstructor()
                            .newInstance() as Activity
                    }.onFailure {
                        Log.e(TAG, "Failed to instantiate embedded MainActivity", it)
                    }
                }
                chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked Instrumentation.newActivity()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook Instrumentation.newActivity()", it)
        }
    }

    fun prewarm(@Suppress("UNUSED_PARAMETER") context: Context) {
        // Isolated module resources are loaded directly via PackageManager in MainActivity.
    }

    fun startEmbedded(context: Context): Boolean {
        return runCatching {
            val intent = Intent().apply {
                setClassName(SETTINGS_PKG, STUB_ACTIVITY_CLASS)
                putExtra(EXTRA_EMBEDDED_ACTIVITY, MainActivity::class.java.name)
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        }.onFailure {
            Log.e(TAG, "Failed to start embedded MainActivity", it)
        }.getOrDefault(false)
    }
}
