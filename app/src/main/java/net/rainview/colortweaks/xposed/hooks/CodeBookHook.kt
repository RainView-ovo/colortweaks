package net.rainview.colortweaks.xposed.hooks

import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.util.Log
import io.github.libxposed.api.XposedModule

object CodeBookHook {
    private const val TAG = "ColorTweaks-CodeBook"
    private const val CLS_AUTOFILL_IME = "com.oplus.autofill.service.AutofillInputMethodService"
    private const val CLS_AUTOFILL_IME_COMPANION = "$CLS_AUTOFILL_IME\$Companion"
    private const val CLS_WORK_HANDLER = "$CLS_AUTOFILL_IME\$workHandler\$1"
    private const val CLS_OPLUS_INPUT_MANAGER = "android.hardware.input.OplusInputManager"
    private const val DEFAULT_DELAY_MS = 150L
    private const val MSG_INPUT = 0
    private const val MSG_INPUT_SPECIAL = 1
    private const val MSG_STOP = 2

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        isInstantSmsCodeEnabled: () -> Boolean,
        getSmsInputDelayMs: () -> Long,
    ) {
        hookInputSmsCode(module, classLoader, isInstantSmsCodeEnabled)
        hookWorkHandlerDelay(module, isInstantSmsCodeEnabled, getSmsInputDelayMs)
        hookSetNumberWithDelay(module, classLoader, isInstantSmsCodeEnabled, getSmsInputDelayMs)
    }

    private fun hookInputSmsCode(
        module: XposedModule,
        classLoader: ClassLoader,
        isInstantSmsCodeEnabled: () -> Boolean,
    ) {
        runCatching {
            val imeClass = classLoader.loadClass(CLS_AUTOFILL_IME)
            val inputSmsCodeMethod = imeClass.getDeclaredMethod(
                "inputSmsCode",
                String::class.java,
                Boolean::class.javaPrimitiveType,
            )
            val safeCommitTextMethod = imeClass.getDeclaredMethod(
                "safeCommitText",
                CharSequence::class.java,
                Int::class.javaPrimitiveType,
            ).apply { isAccessible = true }
            val workHandlerField = imeClass.getDeclaredField("workHandler").apply {
                isAccessible = true
            }

            module.hook(inputSmsCodeMethod).intercept { chain ->
                if (!isInstantSmsCodeEnabled()) return@intercept chain.proceed()
                val service = chain.thisObject ?: return@intercept chain.proceed()
                val smsCode = chain.args[0] as? String
                val special = chain.args[1] as? Boolean ?: false
                if (smsCode.isNullOrEmpty() || special) return@intercept chain.proceed()

                val committed = runCatching {
                    safeCommitTextMethod.invoke(service, smsCode, smsCode.length) as? Boolean
                }.getOrNull()

                if (committed == true) {
                    runCatching {
                        (workHandlerField.get(service) as? Handler)?.sendEmptyMessage(MSG_STOP)
                    }
                    null
                } else {
                    chain.proceed()
                }
            }
            module.log(Log.INFO, TAG, "Hooked $CLS_AUTOFILL_IME.inputSmsCode()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $CLS_AUTOFILL_IME.inputSmsCode()", it)
        }
    }

    private fun hookWorkHandlerDelay(
        module: XposedModule,
        isInstantSmsCodeEnabled: () -> Boolean,
        getSmsInputDelayMs: () -> Long,
    ) {
        runCatching {
            val sendMessageAtTimeMethod = Handler::class.java.getDeclaredMethod(
                "sendMessageAtTime",
                Message::class.java,
                Long::class.javaPrimitiveType,
            )
            module.hook(sendMessageAtTimeMethod).intercept { chain ->
                val target = chain.thisObject
                if (target == null || target.javaClass.name != CLS_WORK_HANDLER) {
                    return@intercept chain.proceed()
                }
                if (isInstantSmsCodeEnabled()) return@intercept chain.proceed()

                val customDelay = getSmsInputDelayMs().coerceIn(0L, 5000L)
                if (customDelay == DEFAULT_DELAY_MS) return@intercept chain.proceed()

                val msg = chain.args[0] as? Message ?: return@intercept chain.proceed()
                if (msg.what !in MSG_INPUT..MSG_STOP) return@intercept chain.proceed()

                val uptimeMillis = chain.args[1] as? Long ?: return@intercept chain.proceed()
                val now = SystemClock.uptimeMillis()
                // Preserve 75ms InputConnection polling in MSG_INPUT_SPECIAL; only adjust 150ms char intervals.
                if (uptimeMillis - now > 100L) {
                    chain.args[1] = now + customDelay
                }
                chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked Handler.sendMessageAtTime() for $CLS_WORK_HANDLER")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook Handler.sendMessageAtTime()", it)
        }
    }

    private fun hookSetNumberWithDelay(
        module: XposedModule,
        classLoader: ClassLoader,
        isInstantSmsCodeEnabled: () -> Boolean,
        getSmsInputDelayMs: () -> Long,
    ) {
        runCatching {
            val companionClass = classLoader.loadClass(CLS_AUTOFILL_IME_COMPANION)
            val setNumberWithDelayMethod = companionClass.getDeclaredMethod(
                "setNumberWithDelay",
                String::class.java,
            ).apply { isAccessible = true }
            val setNumberFillingMethod = companionClass.getDeclaredMethod(
                "setNumberFilling",
                Boolean::class.javaPrimitiveType,
            )

            module.hook(setNumberWithDelayMethod).intercept { chain ->
                val instant = isInstantSmsCodeEnabled()
                val delayMs = if (instant) 0L else getSmsInputDelayMs().coerceIn(0L, 5000L)
                if (!instant && delayMs == DEFAULT_DELAY_MS) return@intercept chain.proceed()

                val companion = chain.thisObject ?: return@intercept chain.proceed()
                val fillText = chain.args[0] as? String
                if (fillText.isNullOrEmpty()) return@intercept chain.proceed()

                val success = runCatching {
                    val imClass = classLoader.loadClass(CLS_OPLUS_INPUT_MANAGER)
                    val imInstance = imClass.getDeclaredConstructor().newInstance()
                    val setNumberMethod = imClass.getMethod("setNumberByInput", String::class.java)
                    if (delayMs == 0L) {
                        for (ch in fillText) {
                            setNumberMethod.invoke(imInstance, ch.toString())
                        }
                        setNumberFillingMethod.invoke(companion, false)
                    } else {
                        val mainHandler = Handler(Looper.getMainLooper())
                        setNumberFillingMethod.invoke(companion, true)
                        fillText.forEachIndexed { index, ch ->
                            mainHandler.postDelayed(
                                { runCatching { setNumberMethod.invoke(imInstance, ch.toString()) } },
                                index * delayMs,
                            )
                        }
                        mainHandler.postDelayed(
                            { runCatching { setNumberFillingMethod.invoke(companion, false) } },
                            fillText.length * delayMs,
                        )
                    }
                    true
                }.getOrDefault(false)

                if (success) null else chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked $CLS_AUTOFILL_IME_COMPANION.setNumberWithDelay()")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $CLS_AUTOFILL_IME_COMPANION.setNumberWithDelay()", it)
        }
    }
}
