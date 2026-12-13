package net.rainview.colortweaks.xposed.hooks

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

object LauncherHook {
    private const val TAG = "ColorTweaks-Launcher"
    private const val LAUNCHER_PKG = "com.android.launcher"
    private const val PREFS_NAME = "colortweaks_launcher_prefs"
    private const val KEY_BLOCKED_IDS = "blocked_item_ids"
    private const val INJECTED_VIEW_TAG = "colortweaks_block_click_shortcut"

    private const val CLS_POPUP_CONTAINER = "com.android.launcher3.popup.OplusPopupContainerWithArrow"
    private const val CLS_BASE_POPUP_CONTAINER = "com.android.launcher3.popup.PopupContainerWithArrow"
    private const val CLS_ABSTRACT_FLOATING_VIEW = "com.android.launcher3.AbstractFloatingView"
    private const val CLS_ACTIVITY_CONTEXT = "com.android.launcher3.views.ActivityContext"
    private const val CLS_ITEM_INFO = "com.android.launcher3.model.data.ItemInfo"
    private const val CLS_CARD_VIEW = "com.android.launcher3.card.LauncherCardView"
    private const val CLS_WIDGET_HOST_VIEW = "com.android.launcher3.widget.LauncherAppWidgetHostView"
    private const val CLS_SHORTCUT_CONTAINER = "com.android.launcher3.viewcontainer.ShortcutContainer"

    private val blockedIds = ConcurrentHashMap.newKeySet<Long>()
    private val prefsLoaded = AtomicBoolean(false)

    @Volatile
    private var itemInfoClass: Class<*>? = null

    @Volatile
    private var itemIdField: Field? = null

    @Volatile
    private var cardViewClass: Class<*>? = null

    @Volatile
    private var widgetHostViewClass: Class<*>? = null

    @Volatile
    private var shortcutContainerClass: Class<*>? = null

    fun init(
        module: XposedModule,
        classLoader: ClassLoader,
        isBlockWidgetClickEnabled: () -> Boolean,
    ) {
        itemInfoClass = runCatching { classLoader.loadClass(CLS_ITEM_INFO) }.getOrNull()
        itemIdField = runCatching {
            itemInfoClass?.getField("id")?.apply { isAccessible = true }
        }.getOrNull()
        cardViewClass = runCatching { classLoader.loadClass(CLS_CARD_VIEW) }.getOrNull()
        widgetHostViewClass = runCatching { classLoader.loadClass(CLS_WIDGET_HOST_VIEW) }.getOrNull()
        shortcutContainerClass = runCatching { classLoader.loadClass(CLS_SHORTCUT_CONTAINER) }.getOrNull()

        hookPopupContainer(module, classLoader, isBlockWidgetClickEnabled)
        hookComponentTouch(module, cardViewClass, CLS_CARD_VIEW, isBlockWidgetClickEnabled)
        hookComponentTouch(module, widgetHostViewClass, CLS_WIDGET_HOST_VIEW, isBlockWidgetClickEnabled)
        hookComponentTouch(module, shortcutContainerClass, CLS_SHORTCUT_CONTAINER, isBlockWidgetClickEnabled)
    }

    private fun ensurePrefsLoaded(context: Context) {
        if (!prefsLoaded.compareAndSet(false, true)) return
        runCatching {
            val prefs = getLauncherPrefs(context)
            val saved = prefs.getStringSet(KEY_BLOCKED_IDS, emptySet()).orEmpty()
            blockedIds.clear()
            saved.mapNotNullTo(blockedIds) { it.toLongOrNull() }
        }
    }

    private fun getLauncherPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun isItemBlocked(context: Context, itemId: Long): Boolean {
        ensurePrefsLoaded(context)
        return blockedIds.contains(itemId)
    }

    private fun toggleItemBlocked(context: Context, itemId: Long): Boolean {
        ensurePrefsLoaded(context)
        val nowBlocked = if (blockedIds.contains(itemId)) {
            blockedIds.remove(itemId)
            false
        } else {
            blockedIds.add(itemId)
            true
        }
        val serialized = blockedIds.map { it.toString() }.toSet()
        getLauncherPrefs(context).edit().putStringSet(KEY_BLOCKED_IDS, serialized).apply()
        return nowBlocked
    }

    private fun isTargetComponentView(view: View?): Boolean {
        if (view == null) return false
        return (cardViewClass?.isInstance(view) == true) ||
            (widgetHostViewClass?.isInstance(view) == true) ||
            (shortcutContainerClass?.isInstance(view) == true)
    }

    private fun extractItemId(view: View): Long? {
        val infoCls = itemInfoClass ?: return null
        val idFld = itemIdField ?: return null

        val candidateInfo = view.tag?.takeIf { infoCls.isInstance(it) }
            ?: invokeNoArgMethod(view, "getItemInfo")?.takeIf { infoCls.isInstance(it) }
            ?: invokeNoArgMethod(view, "getInfo")?.takeIf { infoCls.isInstance(it) }
            ?: return null

        val rawId = runCatching { idFld.get(candidateInfo) }.getOrNull() ?: return null
        val id = (rawId as? Number)?.toLong() ?: return null
        return id.takeIf { it >= 0L }
    }

    private fun invokeNoArgMethod(target: Any, methodName: String): Any? {
        var cls: Class<*>? = target.javaClass
        while (cls != null && cls != Any::class.java) {
            val method = runCatching { cls.getDeclaredMethod(methodName) }.getOrNull()
            if (method != null) {
                method.isAccessible = true
                return runCatching { method.invoke(target) }.getOrNull()
            }
            cls = cls.superclass
        }
        return null
    }

    private fun hookPopupContainer(
        module: XposedModule,
        classLoader: ClassLoader,
        isBlockWidgetClickEnabled: () -> Boolean,
    ) {
        runCatching {
            val oplusPopupCls = classLoader.loadClass(CLS_POPUP_CONTAINER)
            val basePopupCls = classLoader.loadClass(CLS_BASE_POPUP_CONTAINER)
            val floatingViewCls = classLoader.loadClass(CLS_ABSTRACT_FLOATING_VIEW)
            val activityContextCls = classLoader.loadClass(CLS_ACTIVITY_CONTEXT)

            val reorderAndShowMethod = oplusPopupCls.getDeclaredMethod(
                "reorderAndShow",
                Int::class.javaPrimitiveType,
            )
            val longPressedViewField = findFieldInHierarchy(oplusPopupCls, "mLongPressedView")
            val systemShortcutContainerField = findFieldInHierarchy(basePopupCls, "mSystemShortcutContainer")
            val popupShortcutContainerField = findFieldInHierarchy(oplusPopupCls, "mPopupShortcutContainer")
            val activityContextField = findFieldInHierarchy(basePopupCls, "mActivityContext")
            val inflateAndAddMethod = findMethodInHierarchy(
                oplusPopupCls,
                "inflateAndAdd",
                Int::class.javaPrimitiveType!!,
                ViewGroup::class.java,
            )
            val closeAllOpenViewsMethod = floatingViewCls.getDeclaredMethod(
                "closeAllOpenViews",
                activityContextCls,
            )

            module.hook(reorderAndShowMethod).intercept { chain ->
                val popup = chain.thisObject as? ViewGroup
                if (popup != null && isBlockWidgetClickEnabled()) {
                    runCatching {
                        injectMenuOption(
                            popup = popup,
                            longPressedViewField = longPressedViewField,
                            systemShortcutContainerField = systemShortcutContainerField,
                            popupShortcutContainerField = popupShortcutContainerField,
                            activityContextField = activityContextField,
                            inflateAndAddMethod = inflateAndAddMethod,
                            closeAllOpenViewsMethod = closeAllOpenViewsMethod,
                        )
                    }.onFailure {
                        module.log(Log.ERROR, TAG, "Failed to inject popup menu item", it)
                    }
                }
                chain.proceed()
            }
            module.log(Log.INFO, TAG, "Hooked $CLS_POPUP_CONTAINER.reorderAndShow(int)")
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $CLS_POPUP_CONTAINER", it)
        }
    }

    private fun injectMenuOption(
        popup: ViewGroup,
        longPressedViewField: Field?,
        systemShortcutContainerField: Field?,
        popupShortcutContainerField: Field?,
        activityContextField: Field?,
        inflateAndAddMethod: Method?,
        closeAllOpenViewsMethod: Method,
    ) {
        val targetView = longPressedViewField?.get(popup) as? View ?: return
        if (!isTargetComponentView(targetView)) return
        val itemId = extractItemId(targetView) ?: return

        val context = popup.context
        val res = context.resources
        var shortcutContainer = systemShortcutContainerField?.get(popup) as? LinearLayout
        if (shortcutContainer == null) {
            val containerLayoutId = res.getIdentifier(
                "system_shortcut_icon_text_container",
                "layout",
                LAUNCHER_PKG,
            )
            val popupShortcutContainer = popupShortcutContainerField?.get(popup) as? ViewGroup
            if (containerLayoutId != 0 && popupShortcutContainer != null && inflateAndAddMethod != null) {
                shortcutContainer = inflateAndAddMethod.invoke(
                    popup,
                    containerLayoutId,
                    popupShortcutContainer,
                ) as? LinearLayout
                systemShortcutContainerField?.set(popup, shortcutContainer)
            }
        }
        val container = shortcutContainer ?: return
        if (container.findViewWithTag<View>(INJECTED_VIEW_TAG) != null) return

        val shortcutLayoutId = res.getIdentifier("oplus_deep_shortcut", "layout", LAUNCHER_PKG)
        if (shortcutLayoutId == 0) return

        val shortcutView = LayoutInflater.from(context).inflate(shortcutLayoutId, container, false)
        shortcutView.tag = INJECTED_VIEW_TAG

        val isBlocked = isItemBlocked(context, itemId)
        val isZh = (res.configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault())
            .language.equals("zh", ignoreCase = true)
        val label = if (isBlocked) {
            if (isZh) "解锁卡片" else "Unlock card"
        } else {
            if (isZh) "锁定卡片" else "Lock card"
        }

        val bubbleText = invokeNoArgMethod(shortcutView, "getBubbleText") as? TextView
        bubbleText?.text = label

        val iconView = invokeNoArgMethod(shortcutView, "getIconView") as? View
        if (iconView != null) {
            val iconDrawable = createLockToggleDrawable(context, isBlocked, bubbleText?.currentTextColor)
            if (iconView is ImageView) {
                iconView.setImageDrawable(iconDrawable)
            } else {
                iconView.background = iconDrawable
            }
        }

        val hasExistingItems = container.childCount > 0
        container.addView(shortcutView)
        runCatching {
            val setDividerMethod = shortcutView.javaClass.getMethod(
                "setDividerVisible",
                Boolean::class.javaPrimitiveType,
            )
            setDividerMethod.invoke(shortcutView, hasExistingItems)
        }.onFailure {
            val dividerId = res.getIdentifier("divider", "id", LAUNCHER_PKG)
            if (dividerId != 0) {
                shortcutView.findViewById<View>(dividerId)?.visibility =
                    if (hasExistingItems) View.VISIBLE else View.GONE
            }
        }

        shortcutView.setOnClickListener {
            toggleItemBlocked(context, itemId)
            runCatching {
                val activityCtx = activityContextField?.get(popup)
                if (activityCtx != null) {
                    closeAllOpenViewsMethod.invoke(null, activityCtx)
                }
            }
        }
    }

    private fun createLockToggleDrawable(
        context: Context,
        isBlocked: Boolean,
        preferredColor: Int?,
    ): Drawable {
        val sizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            24f,
            context.resources.displayMetrics,
        ).toInt().coerceAtLeast(24)

        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val fallbackColor = if (isDark) Color.argb(230, 255, 255, 255) else Color.argb(216, 0, 0, 0)
        val strokeColor = preferredColor ?: fallbackColor

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            // Canvas is scaled to a 24x24dp viewport below, so 1.55f equals ~1.55dp stroke width.
            strokeWidth = 1.55f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val scale = sizePx / 24f
        canvas.save()
        canvas.scale(scale, scale)

        // Lock body proportioned to match native ColorOS launcher menu icons
        val bodyRect = RectF(5.5f, 10.75f, 18.5f, 20.25f)
        canvas.drawRoundRect(bodyRect, 2.25f, 2.25f, paint)

        val shacklePath = Path()
        if (isBlocked) {
            // Open shackle (action: Allow click)
            shacklePath.moveTo(8.5f, 10.75f)
            shacklePath.lineTo(8.5f, 7.25f)
            shacklePath.arcTo(RectF(8.5f, 3.75f, 15.5f, 10.75f), 180f, 140f, false)
        } else {
            // Closed shackle (action: Disable click)
            shacklePath.moveTo(8.5f, 10.75f)
            shacklePath.lineTo(8.5f, 7.25f)
            shacklePath.arcTo(RectF(8.5f, 3.75f, 15.5f, 10.75f), 180f, 180f, false)
            shacklePath.lineTo(15.5f, 10.75f)
        }
        canvas.drawPath(shacklePath, paint)

        // Minimal vertical keyhole line matching ColorOS outline icons
        canvas.drawLine(12f, 14.2f, 12f, 16.8f, paint)
        canvas.restore()

        return BitmapDrawable(context.resources, bitmap)
    }

    private fun hookComponentTouch(
        module: XposedModule,
        componentClass: Class<*>?,
        className: String,
        isBlockWidgetClickEnabled: () -> Boolean,
    ) {
        if (componentClass == null) {
            module.log(Log.WARN, TAG, "Component class not found: $className")
            return
        }

        runCatching {
            val onInterceptMethod = findDeclaredMethodUpward(
                componentClass,
                "onInterceptTouchEvent",
                MotionEvent::class.java,
            )
            if (onInterceptMethod != null) {
                module.hook(onInterceptMethod).intercept { chain ->
                    val view = chain.thisObject as? View
                    if (view != null && shouldBlockView(view, isBlockWidgetClickEnabled)) {
                        chain.proceed()
                        return@intercept true
                    }
                    chain.proceed()
                }
                module.log(Log.INFO, TAG, "Hooked $className.onInterceptTouchEvent()")
            }
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $className.onInterceptTouchEvent()", it)
        }

        runCatching {
            val onTouchMethod = findDeclaredMethodUpward(
                componentClass,
                "onTouchEvent",
                MotionEvent::class.java,
            )
            if (onTouchMethod != null) {
                module.hook(onTouchMethod).intercept { chain ->
                    val view = chain.thisObject as? View
                    val ev = chain.args[0] as? MotionEvent
                    if (view != null &&
                        ev != null &&
                        ev.actionMasked == MotionEvent.ACTION_UP &&
                        shouldBlockView(view, isBlockWidgetClickEnabled)
                    ) {
                        runCatching { view.cancelLongPress() }
                        runCatching {
                            val longPressHelper = invokeNoArgMethod(view, "getLongPressHelper")
                            if (longPressHelper != null) {
                                invokeNoArgMethod(longPressHelper, "cancelLongPress")
                            }
                        }
                        return@intercept true
                    }
                    chain.proceed()
                }
                module.log(Log.INFO, TAG, "Hooked $className.onTouchEvent()")
            }
        }.onFailure {
            module.log(Log.ERROR, TAG, "Failed to hook $className.onTouchEvent()", it)
        }
    }

    private fun shouldBlockView(
        view: View,
        isBlockWidgetClickEnabled: () -> Boolean,
    ): Boolean {
        if (!isBlockWidgetClickEnabled()) return false
        val itemId = extractItemId(view) ?: return false
        return isItemBlocked(view.context, itemId)
    }

    private fun findFieldInHierarchy(startClass: Class<*>, fieldName: String): Field? {
        var cls: Class<*>? = startClass
        while (cls != null && cls != Any::class.java) {
            val field = runCatching { cls.getDeclaredField(fieldName) }.getOrNull()
            if (field != null) {
                field.isAccessible = true
                return field
            }
            cls = cls.superclass
        }
        return null
    }

    private fun findMethodInHierarchy(
        startClass: Class<*>,
        methodName: String,
        vararg parameterTypes: Class<*>,
    ): Method? {
        var cls: Class<*>? = startClass
        while (cls != null && cls != Any::class.java) {
            val method = runCatching { cls.getDeclaredMethod(methodName, *parameterTypes) }.getOrNull()
            if (method != null) {
                method.isAccessible = true
                return method
            }
            cls = cls.superclass
        }
        return null
    }

    private fun findDeclaredMethodUpward(
        startClass: Class<*>,
        methodName: String,
        vararg parameterTypes: Class<*>,
    ): Method? {
        var cls: Class<*>? = startClass
        while (cls != null && cls != Any::class.java) {
            val method = runCatching { cls.getDeclaredMethod(methodName, *parameterTypes) }.getOrNull()
            if (method != null) {
                return method
            }
            cls = cls.superclass
        }
        return null
    }
}
