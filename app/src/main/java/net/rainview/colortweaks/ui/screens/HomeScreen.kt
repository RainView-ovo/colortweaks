package net.rainview.colortweaks.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.InputField
import io.github.suqi8.coui.kmp.basic.SearchBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import net.rainview.colortweaks.R
import net.rainview.colortweaks.config.XposedBridgeState
import net.rainview.colortweaks.ui.ConfigBackupAction
import net.rainview.colortweaks.ui.CouiPage
import net.rainview.colortweaks.ui.FeatureRegistry
import net.rainview.colortweaks.ui.Route
import net.rainview.colortweaks.ui.ScopeRegistry

@Composable
fun HomeScreen(
    onNavigate: (Route) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                XposedBridgeState.refreshActiveScopes()
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val activeScopes = XposedBridgeState.activeScopes
    val resolvedScopes = remember(context, activeScopes, resumeTick) {
        ScopeRegistry.resolveAllSorted(context, activeScopes)
    }
    val visiblePackages = remember(resolvedScopes) {
        resolvedScopes.mapTo(mutableSetOf()) { it.spec.packageName }
    }
    val resolvedFeatures = remember(context, visiblePackages, resumeTick) {
        FeatureRegistry.resolveAll(context).filter { it.spec.scopePackage in visiblePackages }
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            listState.animateScrollToItem(0)
        }
    }
    val filteredFeatures = remember(resolvedFeatures, searchQuery) {
        FeatureRegistry.filter(resolvedFeatures, searchQuery)
    }
    val frameworkInfo = XposedBridgeState.hostFrameworkInfo ?: XposedBridgeState.service?.let {
        Triple(it.frameworkName, it.frameworkVersion, it.apiVersion)
    }
    val statusSubtitle = if (frameworkInfo != null) {
        stringResource(
            R.string.home_status_active_subtitle,
            frameworkInfo.first,
            frameworkInfo.second,
            frameworkInfo.third,
        )
    } else {
        stringResource(R.string.home_status_inactive_subtitle)
    }

    val closeSearch = {
        searchQuery = ""
        searchExpanded = false
        focusManager.clearFocus()
    }

    BackHandler(enabled = searchExpanded) {
        closeSearch()
    }

    CouiPage(
        title = stringResource(R.string.home_title),
        modifier = modifier,
        subtitle = if (onBack == null) statusSubtitle else "",
        onBack = onBack,
        useLargeTitle = onBack == null,
        topBarVisible = !searchExpanded,
        listState = listState,
        actions = {
            ConfigBackupAction()
            IconButton(onClick = { onNavigate(Route.ModuleSettings) }) {
                Icon(
                    imageVector = COUIIcons.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    tint = COUITheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        item(key = "search_bar") {
            SearchBar(
                inputField = {
                    InputField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onSearch = { focusManager.clearFocus() },
                        expanded = searchExpanded,
                        onExpandedChange = { searchExpanded = it },
                        label = stringResource(R.string.home_search_placeholder),
                        leadingIcon = {
                            Icon(
                                imageVector = COUIIcons.Search,
                                contentDescription = null,
                                tint = COUITheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.padding(end = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Close,
                                        contentDescription = stringResource(R.string.home_search_clear),
                                        tint = COUITheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        } else {
                            null
                        },
                    )
                },
                expanded = searchExpanded,
                onExpandedChange = { expanded ->
                    searchExpanded = expanded
                    if (!expanded) {
                        searchQuery = ""
                        focusManager.clearFocus()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                outsideEndAction = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = closeSearch)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            color = COUITheme.colorScheme.primary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                },
                content = {},
            )
        }
        if (searchExpanded) {
            if (searchQuery.isNotBlank() && filteredFeatures.isEmpty()) {
                item(key = "search_empty") {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(top = 4.dp, bottom = 10.dp),
                    ) {
                        BasicComponent(
                            title = stringResource(R.string.home_search_empty_title),
                            summary = stringResource(R.string.home_search_empty_summary),
                        )
                    }
                }
            } else {
                filteredFeatures.forEach { feature ->
                    item(key = "feature_${feature.spec.id}") {
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 10.dp),
                        ) {
                            ArrowPreference(
                                title = feature.title,
                                summary = "${feature.scopeName} · ${feature.categoryName}\n${feature.summary}",
                                onClick = {
                                    focusManager.clearFocus()
                                    onNavigate(feature.spec.route)
                                },
                            )
                        }
                    }
                }
            }
        } else {
            resolvedScopes.forEach { app ->
                item(key = app.spec.packageName) {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp),
                    ) {
                        ArrowPreference(
                            title = app.displayName,
                            summary = app.spec.packageName,
                            startAction = app.icon?.let { icon ->
                                {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                }
                            },
                            onClick = { onNavigate(app.spec.route) },
                        )
                    }
                }
            }
        }
    }
}
