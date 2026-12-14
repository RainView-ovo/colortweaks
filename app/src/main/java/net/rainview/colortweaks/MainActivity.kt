package net.rainview.colortweaks

import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ThemeController
import net.rainview.colortweaks.config.UiSettingsState
import net.rainview.colortweaks.config.XposedBridgeState
import net.rainview.colortweaks.ui.ColorOSMotion
import net.rainview.colortweaks.ui.Route
import net.rainview.colortweaks.ui.screens.CodeBookScopeScreen
import net.rainview.colortweaks.ui.screens.HomeScreen
import net.rainview.colortweaks.ui.screens.LauncherScopeScreen
import net.rainview.colortweaks.ui.screens.ModuleSettingsScreen
import net.rainview.colortweaks.ui.screens.OpenSourceCreditsScreen
import net.rainview.colortweaks.ui.screens.SecurityPermissionScreen
import net.rainview.colortweaks.ui.screens.SettingsScopeScreen
import net.rainview.colortweaks.ui.screens.SogouScopeScreen
import net.rainview.colortweaks.ui.screens.SystemFrameworkScreen
import net.rainview.colortweaks.ui.screens.SystemUiScopeScreen
import net.rainview.colortweaks.xposed.hooks.EmbeddedActivityHost
import kotlin.math.roundToInt

// Uses ColorOSMotion constants extracted from oplus-framework-res.apk

class MainActivity : ComponentActivity() {
    private var embeddedResources: Resources? = null
    private var embeddedTheme: Resources.Theme? = null

    private fun resolveEmbeddedResources(): Resources? {
        embeddedResources?.let { return it }
        val base = baseContext ?: return null
        if (base.packageName == BuildConfig.APPLICATION_ID) return null
        val res = EmbeddedActivityHost.getOrLoadModuleResources(base) ?: return null
        @Suppress("DEPRECATION")
        res.updateConfiguration(super.getResources().configuration, super.getResources().displayMetrics)
        embeddedResources = res
        return res
    }

    override fun getResources(): Resources {
        return resolveEmbeddedResources() ?: super.getResources()
    }

    override fun getAssets(): AssetManager {
        return resolveEmbeddedResources()?.assets ?: super.getAssets()
    }

    override fun getTheme(): Resources.Theme {
        val res = resolveEmbeddedResources() ?: return super.getTheme()
        return embeddedTheme ?: res.newTheme().also { theme ->
            theme.applyStyle(R.style.Theme_ColorTweaks, true)
            embeddedTheme = theme
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val isEmbedded = applicationContext.packageName != BuildConfig.APPLICATION_ID ||
            intent?.hasExtra(EmbeddedActivityHost.EXTRA_EMBEDDED_ACTIVITY) == true
        if (isEmbedded) {
            // Preserve the host SubSettings windowAnimationStyle while ensuring no ActionBar is shown.
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            val isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            window.setBackgroundDrawable(
                ColorDrawable(if (isNightMode) Color.BLACK else Color.WHITE),
            )
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        XposedBridgeState.init(this)

        val uiSettings = UiSettingsState(this)
        val navigationEventOwner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = NavigationEventDispatcher()
        }

        setContent {
            val controller = remember(uiSettings.colorSchemeMode) {
                ThemeController(uiSettings.colorSchemeMode)
            }
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides navigationEventOwner,
            ) {
                COUITheme(controller = controller) {
                    val view = LocalView.current
                    val isLightTheme = COUITheme.colorScheme.background.luminance() > 0.5f
                    if (!view.isInEditMode) {
                        SideEffect {
                            WindowCompat.getInsetsController(window, view).apply {
                                isAppearanceLightStatusBars = isLightTheme
                                isAppearanceLightNavigationBars = isLightTheme
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(COUITheme.colorScheme.background),
                    ) {
                        var currentRoute by remember { mutableStateOf(Route.Home) }
                        ColorOSPageHost(
                            targetRoute = currentRoute,
                            onBackCompleted = { currentRoute = parentRouteOf(currentRoute) },
                        ) { route ->
                            when (route) {
                                Route.Home -> HomeScreen(
                                    onNavigate = { currentRoute = it },
                                    onBack = if (isEmbedded) ({ finish() }) else null,
                                )
                                Route.SogouSettings -> SogouScopeScreen(onBack = { currentRoute = Route.Home })
                                Route.SecurityPermissionSettings -> SecurityPermissionScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.SettingsScope -> SettingsScopeScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.CodeBookSettings -> CodeBookScopeScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.LauncherSettings -> LauncherScopeScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.SystemUiSettings -> SystemUiScopeScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.SystemFrameworkSettings -> SystemFrameworkScreen(
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.ModuleSettings -> ModuleSettingsScreen(
                                    uiSettings = uiSettings,
                                    onOpenCredits = { currentRoute = Route.OpenSourceCredits },
                                    onBack = { currentRoute = Route.Home },
                                )
                                Route.OpenSourceCredits -> OpenSourceCreditsScreen(
                                    onBack = { currentRoute = Route.ModuleSettings },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parentRouteOf(route: Route): Route = when (route) {
    Route.OpenSourceCredits -> Route.ModuleSettings
    else -> Route.Home
}

private data class PageMotion(
    val from: Route,
    val to: Route,
    val back: Boolean,
)

@Composable
private fun ColorOSPageHost(
    targetRoute: Route,
    onBackCompleted: () -> Unit,
    content: @Composable (Route) -> Unit,
) {
    var displayedRoute by remember { mutableStateOf(targetRoute) }
    var motion by remember { mutableStateOf<PageMotion?>(null) }
    var width by remember { mutableIntStateOf(1) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(targetRoute) {
        val current = motion?.to ?: displayedRoute
        if (current != targetRoute) {
            displayedRoute = current
            progress.snapTo(0f)
            motion = PageMotion(current, targetRoute, back = targetRoute == parentRouteOf(current))
            progress.animateTo(1f, tween(ColorOSMotion.SLIDE_DURATION_MS, easing = LinearEasing))
            displayedRoute = targetRoute
            motion = null
        }
    }

    BackHandler(enabled = targetRoute != Route.Home) {
        onBackCompleted()
    }

    val activeMotion = motion
    val pageSurface = COUITheme.colorScheme.surface
    val visibleRoutes = remember(activeMotion, displayedRoute) {
        if (activeMotion == null) {
            listOf(displayedRoute)
        } else {
            val backgroundRoute = if (activeMotion.back) activeMotion.to else activeMotion.from
            val foregroundRoute = if (activeMotion.back) activeMotion.from else activeMotion.to
            if (backgroundRoute == foregroundRoute) {
                listOf(foregroundRoute)
            } else {
                listOf(backgroundRoute, foregroundRoute)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (activeMotion != null) androidx.compose.ui.graphics.Color.Black else pageSurface)
            .clipToBounds()
            .onSizeChanged { size -> if (size.width > 0) width = size.width },
    ) {
        for (route in visibleRoutes) {
            key(route) {
                val isForeground = activeMotion == null ||
                    route == (if (activeMotion.back) activeMotion.from else activeMotion.to)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (isForeground) 1f else 0f)
                        .graphicsLayer {
                            val currentMotion = activeMotion
                            if (currentMotion == null) {
                                translationX = 0f
                                alpha = 1f
                                return@graphicsLayer
                            }
                            val raw = progress.value.coerceIn(0f, 1f)
                            if (isForeground) {
                                val fgFraction = if (currentMotion.back) {
                                    ColorOSMotion.CloseExitTranslateEasing.transform(raw)
                                } else {
                                    ColorOSMotion.OpenEnterTranslateEasing.transform(raw)
                                }
                                val shift = if (currentMotion.back) {
                                    width.toFloat() * fgFraction
                                } else {
                                    width.toFloat() * (1f - fgFraction)
                                }
                                translationX = shift.roundToInt().toFloat()
                                alpha = 1f
                            } else {
                                val bgFraction = if (currentMotion.back) {
                                    ColorOSMotion.CloseEnterTranslateEasing.transform(raw)
                                } else {
                                    ColorOSMotion.OpenExitTranslateEasing.transform(raw)
                                }
                                val alphaFraction = ColorOSMotion.AlphaEasing.transform(raw)
                                val shift = if (currentMotion.back) {
                                    -width.toFloat() * ColorOSMotion.PARALLAX_RATIO * (1f - bgFraction)
                                } else {
                                    -width.toFloat() * ColorOSMotion.PARALLAX_RATIO * bgFraction
                                }
                                translationX = shift.roundToInt().toFloat()
                                alpha = if (currentMotion.back) {
                                    ColorOSMotion.BACK_MIN_ALPHA +
                                        (1f - ColorOSMotion.BACK_MIN_ALPHA) * alphaFraction
                                } else {
                                    1f - (1f - ColorOSMotion.BACK_MIN_ALPHA) * alphaFraction
                                }
                            }
                        }
                        .background(pageSurface),
                ) {
                    content(route)
                }
            }
        }
    }
}
