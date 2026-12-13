package net.rainview.colortweaks.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import kotlinx.coroutines.launch
import net.rainview.colortweaks.R
import net.rainview.colortweaks.config.PrefKeys
import net.rainview.colortweaks.config.XposedBridgeState
import net.rainview.colortweaks.ui.CouiPage
import net.rainview.colortweaks.ui.ScopeRegistry
import net.rainview.colortweaks.ui.ScopeRestartAction

@Composable
fun SystemUiScopeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val monetFollowWallpaper = XposedBridgeState.systemuiMonetFollowWallpaper
    val serviceBound = XposedBridgeState.remotePrefs != null
    val unavailableMsg = stringResource(R.string.prefs_unavailable)
    val scopeName = remember(context) {
        ScopeRegistry.resolveLabel(context, PrefKeys.SYSTEMUI_PKG, R.string.scope_systemui_name)
    }

    CouiPage(
        title = scopeName,
        modifier = modifier,
        onBack = onBack,
        actions = {
            ScopeRestartAction(
                packageName = PrefKeys.SYSTEMUI_PKG,
                scopeName = scopeName,
            )
        },
        snackbarHostState = snackbarHostState,
    ) {
        if (!serviceBound) {
            item(key = "service_notice") {
                Card(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                ) {
                    BasicComponent(
                        title = stringResource(R.string.home_status_inactive),
                        summary = unavailableMsg,
                    )
                }
            }
        }

        item(key = "monet_theme") {
            SmallTitle(text = stringResource(R.string.scope_systemui_category_theme))
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = stringResource(R.string.scope_systemui_monet_title),
                    summary = stringResource(R.string.scope_systemui_monet_summary),
                    checked = monetFollowWallpaper,
                    onCheckedChange = { checked ->
                        val saved = XposedBridgeState.setSystemuiMonetFollowWallpaper(checked)
                        if (!saved) {
                            scope.launch {
                                snackbarHostState.showSnackbar(unavailableMsg)
                            }
                        }
                    },
                )
            }
        }
    }
}
