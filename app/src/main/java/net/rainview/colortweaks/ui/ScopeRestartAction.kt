package net.rainview.colortweaks.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.window.WindowDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.rainview.colortweaks.R
import net.rainview.colortweaks.util.RootProcessHelper

@Composable
fun ScopeRestartAction(
    packageName: String,
    scopeName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showRestartDialog by remember { mutableStateOf(false) }

    WindowDialog(
        show = showRestartDialog,
        title = stringResource(R.string.scope_restart_dialog_title, scopeName),
        summary = stringResource(R.string.scope_restart_dialog_summary, packageName),
        onDismissRequest = { showRestartDialog = false },
    ) {
        DialogButtonBar(
            negative = DialogButtonBarAction(stringResource(R.string.common_cancel)) {
                showRestartDialog = false
            },
            positive = DialogButtonBarAction(stringResource(R.string.common_confirm)) {
                showRestartDialog = false
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        RootProcessHelper.restartPackage(packageName)
                    }
                    result.onSuccess {
                        Toast.makeText(
                            context,
                            context.getString(R.string.scope_restart_success, scopeName),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }.onFailure { err ->
                        val msg = err.message ?: err.javaClass.simpleName
                        Toast.makeText(
                            context,
                            context.getString(R.string.scope_restart_failed, msg),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
        )
    }

    IconButton(
        onClick = {
            scope.launch {
                val runningResult = withContext(Dispatchers.IO) {
                    RootProcessHelper.isPackageRunning(packageName)
                }
                runningResult.onSuccess { running ->
                    if (running) {
                        showRestartDialog = true
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.scope_not_running, scopeName),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }.onFailure { err ->
                    val msg = err.message ?: err.javaClass.simpleName
                    Toast.makeText(
                        context,
                        context.getString(R.string.scope_restart_failed, msg),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        },
    ) {
        Icon(
            imageVector = COUIIcons.Refresh,
            contentDescription = stringResource(R.string.action_restart_scope),
            tint = COUITheme.colorScheme.onSurface,
        )
    }
}
