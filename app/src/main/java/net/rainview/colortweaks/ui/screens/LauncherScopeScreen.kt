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
fun LauncherScopeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val blockWidgetClick = XposedBridgeState.launcherBlockWidgetClick
    val serviceBound = XposedBridgeState.remotePrefs != null
    val unavailableMsg = stringResource(R.string.prefs_unavailable)
    val scopeName = remember(context) {
        ScopeRegistry.resolveLabel(context, PrefKeys.LAUNCHER_PKG, R.string.scope_launcher_name)
    }

    CouiPage(
        title = scopeName,
        modifier = modifier,
        onBack = onBack,
        actions = {
            ScopeRestartAction(
                packageName = PrefKeys.LAUNCHER_PKG,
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

        item(key = "widget_interaction") {
            SmallTitle(text = stringResource(R.string.scope_launcher_category_widgets))
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = stringResource(R.string.scope_launcher_block_widget_click_title),
                    summary = stringResource(R.string.scope_launcher_block_widget_click_summary),
                    checked = blockWidgetClick,
                    onCheckedChange = { checked ->
                        if (!XposedBridgeState.setLauncherBlockWidgetClick(checked)) {
                            scope.launch { snackbarHostState.showSnackbar(unavailableMsg) }
                        }
                    },
                )
            }
        }
    }
}
