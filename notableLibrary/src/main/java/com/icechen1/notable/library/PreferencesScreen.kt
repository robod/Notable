package com.icechen1.notable.library

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.icechen1.notable.library.utils.BackupHelper

private val FALLBACK_PRIMARY = 0xFF0099CC.toInt()

private data class PrefState(
    val onClickAction: String,
    val shortcut: Boolean,
    val showOnLockScreen: Boolean,
    val enableHistory: Boolean,
    val expandButtons: Boolean,
    val swipe: Boolean,
    val saveOnLongClick: Boolean,
    val priority: String,
    val appLanguage: String,
    val darkTheme: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferencesScreen(
    proFeatures: Boolean,
    darkTheme: Boolean,
    onLanguage: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onRingtone: () -> Unit,
    onBack: () -> Unit,
    pendingImport: BackupHelper.ImportPlan? = null,
    onConfirmImport: (BackupHelper.ImportMode) -> Unit = {},
    onDismissImport: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { defaultSharedPreferences(context) }
    var version by remember { mutableIntStateOf(0) }
    var listDialogKey by remember { mutableStateOf<String?>(null) }

    val state = remember(version) {
        PrefState(
            onClickAction = prefs.getString("onClickAction", "2") ?: "2",
            shortcut = prefs.getBoolean("shortcut", true),
            showOnLockScreen = prefs.getBoolean("show_on_lock_screen", false),
            enableHistory = prefs.getBoolean("enable_history", true),
            expandButtons = prefs.getBoolean("expand_buttons", true),
            swipe = prefs.getBoolean("swipe", false),
            saveOnLongClick = prefs.getBoolean("save_on_long_click", false),
            priority = prefs.getString("priority", "normal") ?: "normal",
            appLanguage = prefs.getString("app_language", "") ?: "",
            darkTheme = prefs.getBoolean("dark_theme", false)
        )
    }

    val primaryColor = Color(themeColor(context, androidx.appcompat.R.attr.colorPrimary, FALLBACK_PRIMARY))
    val backgroundColor = Color(
        themeColor(
            context,
            android.R.attr.colorBackground,
            if (darkTheme) 0xFF303030.toInt() else 0xFFFFFFFF.toInt()
        )
    )
    val textColor = Color(
        themeColor(
            context,
            android.R.attr.textColorPrimary,
            if (darkTheme) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        )
    )
    val summaryColor = Color(
        themeColor(
            context,
            android.R.attr.textColorSecondary,
            if (darkTheme) 0xFFB0B0B0.toInt() else 0xFF696969.toInt()
        )
    )
    val backIcon = themeDrawable(context, R.attr.ic_action_back, R.drawable.ic_action_back)
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = primaryColor,
        checkedBorderColor = primaryColor,
        checkedIconColor = primaryColor,
        uncheckedThumbColor = summaryColor,
        uncheckedTrackColor = Color.Transparent,
        uncheckedBorderColor = summaryColor,
        uncheckedIconColor = Color.Transparent
    )
    val supportsLanguage = Build.VERSION.SDK_INT >= 33

    fun applyBool(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        version++
    }

    val rootModifier = if (Build.VERSION.SDK_INT >= 35) {
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .windowInsetsPadding(WindowInsets.systemBars)
    } else {
        Modifier
            .fillMaxSize()
            .background(backgroundColor)
    }

    Box(modifier = rootModifier) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                modifier = Modifier.shadow(2.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryColor,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(backIcon),
                            contentDescription = stringResource(R.string.back),
                            tint = Color.White
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp)
            ) {
                CategoryHeader(stringResource(R.string.general), primaryColor)
                PreferenceRow(
                    title = stringResource(R.string.onclick_text),
                    summary = stringResource(R.string.onclick_description),
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = { listDialogKey = "onClickAction" }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.toggle_shortcut),
                    summary = stringResource(R.string.create_shortcut),
                    checked = state.shortcut,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("shortcut", it) }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.on_lock_screen_title),
                    summary = stringResource(R.string.on_lock_screen_desc),
                    checked = state.showOnLockScreen,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("show_on_lock_screen", it) }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.enable_history),
                    summary = stringResource(R.string.enable_history_summary),
                    checked = state.enableHistory,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("enable_history", it) }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.hide_expandable_options),
                    summary = stringResource(R.string.hide_expadable_description),
                    checked = state.expandButtons,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("expand_buttons", it) }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.swiping_allow),
                    summary = stringResource(R.string.swiping_desc),
                    checked = state.swipe,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("swipe", it) }
                )
                PreferenceSwitchRow(
                    title = stringResource(R.string.long_click_title),
                    summary = stringResource(R.string.long_click_desc),
                    checked = state.saveOnLongClick,
                    enabled = true,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("save_on_long_click", it) }
                )
                PreferenceRow(
                    title = stringResource(R.string.priority),
                    summary = stringResource(R.string.priority_info),
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = { listDialogKey = "priority" }
                )
                PreferenceRow(
                    title = stringResource(R.string.ringtone_info),
                    summary = stringResource(R.string.donate_only),
                    enabled = proFeatures,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = onRingtone
                )

                CategoryHeader(stringResource(R.string.app_language), primaryColor)
                PreferenceRow(
                    title = stringResource(R.string.app_language),
                    summary = stringResource(
                        if (supportsLanguage) R.string.app_language_summary
                        else R.string.app_language_unsupported
                    ),
                    enabled = supportsLanguage,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = { listDialogKey = "app_language" }
                )

                CategoryHeader(stringResource(R.string.backup_category), primaryColor)
                PreferenceRow(
                    title = stringResource(R.string.export_backup),
                    summary = stringResource(R.string.export_backup_summary),
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = onExport
                )
                PreferenceRow(
                    title = stringResource(R.string.import_backup),
                    summary = stringResource(R.string.import_backup_summary),
                    textColor = textColor,
                    summaryColor = summaryColor,
                    onClick = onImport
                )

                CategoryHeader(stringResource(R.string.theme), primaryColor)
                PreferenceSwitchRow(
                    title = stringResource(R.string.DarkTheme),
                    summary = stringResource(R.string.donate_only),
                    checked = state.darkTheme,
                    enabled = proFeatures,
                    textColor = textColor,
                    summaryColor = summaryColor,
                    switchColors = switchColors,
                    onCheckedChange = { applyBool("dark_theme", it) }
                )
            }
        }
    }

    val importPlan = pendingImport
    if (importPlan != null) {
        AlertDialog(
            onDismissRequest = onDismissImport,
            title = { Text(stringResource(R.string.import_dialog_title)) },
            confirmButton = {
                Row {
                    if (importPlan.existingCount > 0) {
                        TextButton(onClick = {
                            onConfirmImport(BackupHelper.ImportMode.REPLACE_EXISTING)
                        }) {
                            Text(stringResource(R.string.import_replace), color = primaryColor)
                        }
                    }
                    TextButton(onClick = {
                        onConfirmImport(BackupHelper.ImportMode.KEEP_EXISTING)
                    }) {
                        Text(stringResource(R.string.import_confirm), color = primaryColor)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissImport) {
                    Text(stringResource(android.R.string.cancel), color = primaryColor)
                }
            },
            text = {
                Column {
                    Text(
                        text = stringResource(
                            R.string.import_dialog_summary,
                            importPlan.newCount,
                            importPlan.existingCount
                        ),
                        color = textColor
                    )
                    Spacer(modifier = Modifier.heightIn(min = 8.dp))
                    Text(
                        text = stringResource(R.string.import_dialog_note),
                        color = summaryColor,
                        fontSize = 14.sp
                    )
                }
            }
        )
    }

    val openDialog = listDialogKey
    if (openDialog != null) {
        val entriesRes: Int
        val valuesRes: Int
        val titleRes: Int
        val current: String
        when (openDialog) {
            "onClickAction" -> {
                entriesRes = R.array.onclick_action
                valuesRes = R.array.onclick_action_values
                titleRes = R.string.choose
                current = state.onClickAction
            }
            "priority" -> {
                entriesRes = R.array.priority_choice
                valuesRes = R.array.priority_values
                titleRes = R.string.priority
                current = state.priority
            }
            else -> {
                entriesRes = R.array.app_language_names
                valuesRes = R.array.app_language_values
                titleRes = R.string.app_language
                current = state.appLanguage
            }
        }
        val entries = context.resources.getStringArray(entriesRes)
        val values = context.resources.getStringArray(valuesRes)
        val selectedIndex = values.indexOf(current).coerceAtLeast(0)

        AlertDialog(
            onDismissRequest = { listDialogKey = null },
            title = { Text(stringResource(titleRes)) },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { listDialogKey = null }) {
                    Text(stringResource(android.R.string.cancel), color = primaryColor)
                }
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    itemsIndexed(entries.toList()) { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val value = values[index]
                                    prefs.edit().putString(openDialog, value).apply()
                                    version++
                                    if (openDialog == "app_language") {
                                        onLanguage(value)
                                    }
                                    listDialogKey = null
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = index == selectedIndex,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = primaryColor,
                                    unselectedColor = summaryColor
                                )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = entry,
                                color = textColor,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun CategoryHeader(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun PreferenceRow(
    title: String,
    summary: String,
    textColor: Color,
    summaryColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) textColor else textColor.copy(alpha = 0.6f),
                fontSize = 16.sp
            )
            Text(
                text = summary,
                color = summaryColor.copy(alpha = if (enabled) 1f else 0.6f),
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun PreferenceSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean,
    textColor: Color,
    summaryColor: Color,
    switchColors: SwitchColors,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) textColor else textColor.copy(alpha = 0.6f),
                fontSize = 16.sp
            )
            Text(
                text = summary,
                color = summaryColor.copy(alpha = if (enabled) 1f else 0.6f),
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = switchColors
        )
    }
}
