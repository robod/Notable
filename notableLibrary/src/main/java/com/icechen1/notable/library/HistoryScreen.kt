package com.icechen1.notable.library

import android.os.Build
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.icechen1.notable.library.utils.NotificationItem
import humanize.Humanize.naturalTime
import kotlinx.coroutines.launch
import java.util.Date

private val FALLBACK_PRIMARY = 0xFF0099CC.toInt()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    darkTheme: Boolean,
    refreshKey: Int,
    loadItems: (String, Boolean) -> List<NotificationItem>,
    countDismissed: () -> Int,
    onItemClick: (NotificationItem) -> Unit,
    onRestore: (NotificationItem) -> Unit,
    onDelete: (NotificationItem) -> Unit,
    onUndoDelete: (NotificationItem) -> Unit,
    onClearHistory: () -> List<NotificationItem>,
    onUndoClear: (List<NotificationItem>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var filter by rememberSaveable { mutableStateOf("") }
    var groupByColor by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val query = filter.trim()
    val items = remember(query, groupByColor, refreshKey) {
        loadItems(query, groupByColor)
    }
    val dismissedCount = remember(items) { countDismissed() }

    val primaryColor = Color(themeColor(context, androidx.appcompat.R.attr.colorPrimary, FALLBACK_PRIMARY))
    val accentColor = Color(themeColor(context, androidx.appcompat.R.attr.colorAccent, FALLBACK_PRIMARY))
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
    val hintColor = Color(
        themeColor(
            context,
            android.R.attr.textColorHint,
            if (darkTheme) 0xFF8E8E8E.toInt() else 0xFF696969.toInt()
        )
    )
    val backIcon = themeDrawable(context, R.attr.ic_action_back, R.drawable.ic_action_back)
    val overflowIcon = themeDrawable(
        context,
        R.attr.ic_menu_moreoverflow,
        R.drawable.ic_menu_moreoverflow_normal_holo_dark
    )

    fun showUndo(onUndo: () -> Unit) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.deleted_item),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    fun deleteWithUndo(item: NotificationItem) {
        onDelete(item)
        showUndo { onUndoDelete(item) }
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
                title = { Text(stringResource(R.string.menu_history)) },
                modifier = Modifier.shadow(2.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = primaryColor,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(backIcon),
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            painter = painterResource(overflowIcon),
                            contentDescription = stringResource(R.string.more_options),
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.group_by_color)) },
                            trailingIcon = {
                                Checkbox(
                                    checked = groupByColor,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = primaryColor,
                                        checkmarkColor = Color.White
                                    )
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                groupByColor = !groupByColor
                            }
                        )
                        if (dismissedCount > 0) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.clear_history)) },
                                onClick = {
                                    menuExpanded = false
                                    confirmClear = true
                                }
                            )
                        }
                    }
                }
            )

            BasicTextField(
                value = filter,
                onValueChange = { filter = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                singleLine = true,
                textStyle = TextStyle(color = textColor, fontSize = 16.sp),
                cursorBrush = SolidColor(primaryColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                decorationBox = { innerTextField ->
                    Box {
                        if (filter.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                color = hintColor,
                                fontSize = 16.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (items.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (query.isEmpty()) R.string.no_history else R.string.no_results
                        ),
                        color = textColor,
                        fontSize = 16.sp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = items, key = { it.id }) { item ->
                            SwipeableHistoryRow(
                                item = item,
                                darkTheme = darkTheme,
                                accentColor = accentColor,
                                textColor = textColor,
                                onItemClick = onItemClick,
                                onRestore = onRestore,
                                onSwiped = { deleteWithUndo(item) }
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            text = { Text(stringResource(R.string.clear_history_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    val removed = onClearHistory()
                    if (removed.isNotEmpty()) {
                        showUndo { onUndoClear(removed) }
                    }
                }) {
                    Text(stringResource(android.R.string.ok), color = primaryColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(android.R.string.cancel), color = primaryColor)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableHistoryRow(
    item: NotificationItem,
    darkTheme: Boolean,
    accentColor: Color,
    textColor: Color,
    onItemClick: (NotificationItem) -> Unit,
    onRestore: (NotificationItem) -> Unit,
    onSwiped: () -> Unit
) {
    if (item.dismissed) {
        val state = rememberSwipeToDismissBoxState()
        LaunchedEffect(state.currentValue) {
            if (state.currentValue != SwipeToDismissBoxValue.Settled) {
                onSwiped()
            }
        }
        SwipeToDismissBox(
            state = state,
            backgroundContent = {},
            enableDismissFromStartToEnd = true,
            enableDismissFromEndToStart = true
        ) {
            HistoryRow(
                item = item,
                darkTheme = darkTheme,
                accentColor = accentColor,
                textColor = textColor,
                onItemClick = onItemClick,
                onRestore = onRestore
            )
        }
    } else {
        HistoryRow(
            item = item,
            darkTheme = darkTheme,
            accentColor = accentColor,
            textColor = textColor,
            onItemClick = onItemClick,
            onRestore = onRestore
        )
    }
}

@Composable
private fun HistoryRow(
    item: NotificationItem,
    darkTheme: Boolean,
    accentColor: Color,
    textColor: Color,
    onItemClick: (NotificationItem) -> Unit,
    onRestore: (NotificationItem) -> Unit
) {
    val context = LocalContext.current
    val selectedColor = Color(
        themeColor(
            context,
            R.attr.selected,
            if (darkTheme) 0xFF757575.toInt() else 0xFFE0E0E0.toInt()
        )
    )
    val separatorColor = Color(
        themeColor(
            context,
            R.attr.separator,
            if (darkTheme) 0xFF616161.toInt() else 0xFFEAEAEA.toInt()
        )
    )
    val dateIcon = themeDrawable(context, R.attr.ic_date, R.drawable.ic_action_action_query_builder)
    val alarmIcon = themeDrawable(
        context,
        R.attr.ic_action_device_access_alarms,
        R.drawable.ic_action_device_access_alarms_light
    )
    val iconRes = when (item.icon) {
        NotificationItem.CHECKMARK_GREEN -> R.drawable.ic_checkmark_green
        NotificationItem.CHECKMARK_ORANGE -> R.drawable.ic_checkmark_orange
        NotificationItem.CHECKMARK_RED -> R.drawable.ic_checkmark_red
        else -> R.drawable.ic_checkmark_blue
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (item.dismissed) selectedColor else Color.Transparent)
            .then(
                if (!item.dismissed) {
                    Modifier.clickable { onItemClick(item) }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 5.dp)
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.padding(start = 16.dp)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
            ) {
                Text(
                    text = item.title ?: "",
                    color = textColor,
                    fontSize = 18.sp
                )
                Text(
                    text = item.longText ?: "",
                    color = textColor,
                    fontSize = 14.sp
                )
                if (item.pinned) {
                    Text(
                        text = stringResource(R.string.pinned_label),
                        color = accentColor,
                        fontSize = 14.sp
                    )
                }
            }
            Column(
                modifier = Modifier.padding(end = 16.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(dateIcon),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = DateFormat.getDateFormat(context).format(Date(item.time)) + " " +
                            DateFormat.getTimeFormat(context).format(Date(item.time)),
                        color = textColor,
                        fontSize = 14.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.alpha(if (item.reminderTime > 0) 1f else 0f)
                ) {
                    Icon(
                        painter = painterResource(alarmIcon),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (item.reminderTime > 0) {
                            naturalTime(Date(item.reminderTime)).toString()
                        } else {
                            stringResource(R.string.not_set)
                        },
                        color = textColor,
                        fontSize = 14.sp
                    )
                }
                if (item.dismissed) {
                    Text(
                        text = stringResource(R.string.restore),
                        color = accentColor,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onRestore(item) }
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(1.dp)
                .background(separatorColor)
        )
    }
}
