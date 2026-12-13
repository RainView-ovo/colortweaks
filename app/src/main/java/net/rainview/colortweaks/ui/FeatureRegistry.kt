package net.rainview.colortweaks.ui

import android.content.Context
import androidx.annotation.StringRes
import net.rainview.colortweaks.R
import net.rainview.colortweaks.config.PrefKeys

data class FeatureItemSpec(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val summaryRes: Int,
    @param:StringRes val categoryRes: Int,
    val scopePackage: String,
    @param:StringRes val scopeFallbackNameRes: Int,
    val route: Route,
)

data class ResolvedFeatureItem(
    val spec: FeatureItemSpec,
    val title: String,
    val summary: String,
    val scopeName: String,
    val categoryName: String,
)

object FeatureRegistry {
    val features: List<FeatureItemSpec> = listOf(
        FeatureItemSpec(
            id = PrefKeys.SYS_DISABLE_APP_START_CONFIRM,
            titleRes = R.string.scope_sys_app_start_title,
            summaryRes = R.string.scope_sys_app_start_summary,
            categoryRes = R.string.scope_sys_category_launch,
            scopePackage = PrefKeys.SYSTEM_FRAMEWORK_PKG,
            scopeFallbackNameRes = R.string.scope_sys_name,
            route = Route.SystemFrameworkSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.SYS_DISABLE_MINI_PROGRAM_CONFIRM,
            titleRes = R.string.scope_sys_mini_program_title,
            summaryRes = R.string.scope_sys_mini_program_summary,
            categoryRes = R.string.scope_sys_category_launch,
            scopePackage = PrefKeys.SYSTEM_FRAMEWORK_PKG,
            scopeFallbackNameRes = R.string.scope_sys_name,
            route = Route.SystemFrameworkSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.SYSTEMUI_MONET_FOLLOW_WALLPAPER,
            titleRes = R.string.scope_systemui_monet_title,
            summaryRes = R.string.scope_systemui_monet_summary,
            categoryRes = R.string.scope_systemui_category_theme,
            scopePackage = PrefKeys.SYSTEMUI_PKG,
            scopeFallbackNameRes = R.string.scope_systemui_name,
            route = Route.SystemUiSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.LAUNCHER_BLOCK_WIDGET_CLICK,
            titleRes = R.string.scope_launcher_block_widget_click_title,
            summaryRes = R.string.scope_launcher_block_widget_click_summary,
            categoryRes = R.string.scope_launcher_category_widgets,
            scopePackage = PrefKeys.LAUNCHER_PKG,
            scopeFallbackNameRes = R.string.scope_launcher_name,
            route = Route.LauncherSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.CODEBOOK_INSTANT_SMS_CODE,
            titleRes = R.string.scope_codebook_instant_sms_title,
            summaryRes = R.string.scope_codebook_instant_sms_summary,
            categoryRes = R.string.scope_codebook_category_autofill,
            scopePackage = PrefKeys.CODEBOOK_PKG,
            scopeFallbackNameRes = R.string.scope_codebook_name,
            route = Route.CodeBookSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.CODEBOOK_SMS_INPUT_DELAY_MS,
            titleRes = R.string.scope_codebook_sms_delay_title,
            summaryRes = R.string.scope_codebook_sms_delay_dialog_summary,
            categoryRes = R.string.scope_codebook_category_autofill,
            scopePackage = PrefKeys.CODEBOOK_PKG,
            scopeFallbackNameRes = R.string.scope_codebook_name,
            route = Route.CodeBookSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.SEC_READ_APPS_WHITELIST,
            titleRes = R.string.scope_sec_perm_read_apps_title,
            summaryRes = R.string.scope_sec_perm_read_apps_summary,
            categoryRes = R.string.scope_sec_perm_category_permissions,
            scopePackage = PrefKeys.SECURITY_PERM_PKG,
            scopeFallbackNameRes = R.string.scope_sec_perm_name,
            route = Route.SecurityPermissionSettings,
        ),
        FeatureItemSpec(
            id = PrefKeys.SETTINGS_DEFAULT_SHOW_SYSTEM_APPS,
            titleRes = R.string.scope_settings_show_system_title,
            summaryRes = R.string.scope_settings_show_system_summary,
            categoryRes = R.string.scope_settings_category_app_manager,
            scopePackage = PrefKeys.SETTINGS_PKG,
            scopeFallbackNameRes = R.string.scope_settings_name,
            route = Route.SettingsScope,
        ),
        FeatureItemSpec(
            id = PrefKeys.SETTINGS_SHOW_APP_SIZE,
            titleRes = R.string.scope_settings_show_app_size_title,
            summaryRes = R.string.scope_settings_show_app_size_summary,
            categoryRes = R.string.scope_settings_category_app_manager,
            scopePackage = PrefKeys.SETTINGS_PKG,
            scopeFallbackNameRes = R.string.scope_settings_name,
            route = Route.SettingsScope,
        ),
        FeatureItemSpec(
            id = PrefKeys.SETTINGS_DISABLE_APP_WITHOUT_PASSWORD,
            titleRes = R.string.scope_settings_disable_no_pwd_title,
            summaryRes = R.string.scope_settings_disable_no_pwd_summary,
            categoryRes = R.string.scope_settings_category_app_details,
            scopePackage = PrefKeys.SETTINGS_PKG,
            scopeFallbackNameRes = R.string.scope_settings_name,
            route = Route.SettingsScope,
        ),
        FeatureItemSpec(
            id = PrefKeys.SETTINGS_SYSTEM_UPDATE_MODE,
            titleRes = R.string.scope_settings_system_update_title,
            summaryRes = R.string.scope_settings_system_update_summary,
            categoryRes = R.string.scope_settings_category_system_update,
            scopePackage = PrefKeys.SETTINGS_PKG,
            scopeFallbackNameRes = R.string.scope_settings_name,
            route = Route.SettingsScope,
        ),
        FeatureItemSpec(
            id = PrefKeys.SETTINGS_OTA_CARD_MODE,
            titleRes = R.string.scope_settings_ota_card_title,
            summaryRes = R.string.scope_settings_ota_card_summary,
            categoryRes = R.string.scope_settings_category_about_device,
            scopePackage = PrefKeys.SETTINGS_PKG,
            scopeFallbackNameRes = R.string.scope_settings_name,
            route = Route.SettingsScope,
        ),
        FeatureItemSpec(
            id = PrefKeys.SOGOU_HIDE_AI_WRITER,
            titleRes = R.string.scope_sogou_hide_ai_writer_title,
            summaryRes = R.string.scope_sogou_hide_ai_writer_summary,
            categoryRes = R.string.scope_sogou_category_ui,
            scopePackage = PrefKeys.SOGOU_PKG,
            scopeFallbackNameRes = R.string.scope_sogou_name,
            route = Route.SogouSettings,
        ),
    )

    fun resolveAll(context: Context): List<ResolvedFeatureItem> {
        val scopeNameCache = mutableMapOf<String, String>()
        return features.map { spec ->
            val scopeName = scopeNameCache.getOrPut(spec.scopePackage) {
                ScopeRegistry.resolveLabel(context, spec.scopePackage, spec.scopeFallbackNameRes)
            }
            ResolvedFeatureItem(
                spec = spec,
                title = context.getString(spec.titleRes),
                summary = context.getString(spec.summaryRes).replace('\n', ' '),
                scopeName = scopeName,
                categoryName = context.getString(spec.categoryRes),
            )
        }
    }

    fun filter(items: List<ResolvedFeatureItem>, query: String): List<ResolvedFeatureItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return items.filter { item ->
            item.title.contains(trimmed, ignoreCase = true) ||
                item.summary.contains(trimmed, ignoreCase = true)
        }
    }
}
