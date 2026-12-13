package net.rainview.colortweaks.ui.screens

import androidx.compose.animation.AnimatedVisibility
import net.rainview.colortweaks.ui.ColorOSMotion
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SnackbarHostState
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.window.WindowDialog
import kotlinx.coroutines.launch
import net.rainview.colortweaks.R
import net.rainview.colortweaks.config.PrefKeys
import net.rainview.colortweaks.config.XposedBridgeState
import net.rainview.colortweaks.ui.CouiPage
import net.rainview.colortweaks.ui.ScopeRegistry
import net.rainview.colortweaks.ui.ScopeRestartAction

@Composable
fun CodeBookScopeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val instantSmsCode = XposedBridgeState.codebookInstantSmsCode
    val smsInputDelayMs = XposedBridgeState.codebookSmsInputDelayMs
    val serviceBound = XposedBridgeState.remotePrefs != null
    val unavailableMsg = stringResource(R.string.prefs_unavailable)
    val scopeName = remember(context) {
        ScopeRegistry.resolveLabel(context, PrefKeys.CODEBOOK_PKG, R.string.scope_codebook_name)
    }

    var showDelayDialog by remember { mutableStateOf(false) }
    var delayInput by remember { mutableStateOf(smsInputDelayMs.toString()) }

    WindowDialog(
        show = showDelayDialog,
        title = stringResource(R.string.scope_codebook_sms_delay_title),
        summary = stringResource(R.string.scope_codebook_sms_delay_dialog_summary),
        onDismissRequest = { showDelayDialog = false },
    ) {
        TextField(
            value = delayInput,
            onValueChange = { text ->
                delayInput = text.filter { it.isDigit() }.take(4)
            },
            label = stringResource(R.string.scope_codebook_sms_delay_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        DialogButtonBar(
            negative = DialogButtonBarAction(stringResource(R.string.common_cancel)) {
                showDelayDialog = false
            },
            positive = DialogButtonBarAction(stringResource(R.string.common_confirm)) {
                val parsed = delayInput.toIntOrNull()
                if (parsed != null) {
                    val saved = XposedBridgeState.setCodebookSmsInputDelayMs(parsed)
                    if (!saved) {
                        scope.launch {
                            snackbarHostState.showSnackbar(unavailableMsg)
                        }
                    }
                }
                showDelayDialog = false
            },
        )
    }

    CouiPage(
        title = scopeName,
        modifier = modifier,
        onBack = onBack,
        actions = {
            ScopeRestartAction(
                packageName = PrefKeys.CODEBOOK_PKG,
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

        item(key = "autofill") {
            SmallTitle(text = stringResource(R.string.scope_codebook_category_autofill))
            Card(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 12.dp),
            ) {
                SwitchPreference(
                    title = stringResource(R.string.scope_codebook_instant_sms_title),
                    summary = stringResource(R.string.scope_codebook_instant_sms_summary),
                    checked = instantSmsCode,
                    onCheckedChange = { checked ->
                        val saved = XposedBridgeState.setCodebookInstantSmsCode(checked)
                        if (!saved) {
                            scope.launch {
                                snackbarHostState.showSnackbar(unavailableMsg)
                            }
                        }
                    },
                )
                AnimatedVisibility(
                    visible = !instantSmsCode,
                    enter = ColorOSMotion.expandEnter(),
                    exit = ColorOSMotion.expandExit(),
                ) {
                    ArrowPreference(
                        title = stringResource(R.string.scope_codebook_sms_delay_title),
                        summary = stringResource(R.string.scope_codebook_sms_delay_summary, smsInputDelayMs),
                        onClick = {
                            delayInput = smsInputDelayMs.toString()
                            showDelayDialog = true
                        },
                    )
                }
            }
        }
    }
}
