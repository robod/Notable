package com.icechen1.notable.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.SpannableString
import android.text.format.DateFormat
import android.text.style.URLSpan
import android.text.util.Linkify
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.icechen1.notable.library.utils.NotificationItem
import kotlinx.coroutines.launch

private const val LINK_TAG = "URL"
private const val DIVIDER_COLOR = 0x4C909090
private const val BUTTON_DIVIDER_COLOR = 0x90909090
private val FALLBACK_PRIMARY = 0xFF0099CC.toInt()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    item: NotificationItem?,
    darkTheme: Boolean,
    historyVisible: Boolean,
    onTogglePin: () -> Boolean?,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    onUndo: () -> Unit,
    onTimeout: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pinned by remember { mutableStateOf(item?.pinned ?: false) }
    var donePending by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val primaryColor = themeColor(context, androidx.appcompat.R.attr.colorPrimary, FALLBACK_PRIMARY)
    val fallbackText = if (darkTheme) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val textColor = Color(themeColor(context, android.R.attr.textColorPrimary, fallbackText))
    val linkColor = Color(themeColor(context, android.R.attr.textColorLink, primaryColor))
    val backIcon = themeDrawable(context, R.attr.ic_action_back, R.drawable.ic_action_back)
    val editIcon = themeDrawable(context, R.attr.ic_action_edit, R.drawable.ic_action_image_edit_light)
    val doneIcon = themeDrawable(context, R.attr.ic_action_done, R.drawable.ic_action_done)
    val alarmIcon = themeDrawable(
        context,
        R.attr.ic_action_device_access_alarms,
        R.drawable.ic_action_device_access_alarms_light
    )

    val current = item
    val displayText = when {
        current == null -> "Loading..."
        else -> {
            val newLine = System.getProperty("line.separator")
            val longText = current.longText?.takeIf { it.isNotEmpty() && it != "Notable" }
            val title = current.title ?: ""
            if (longText != null) title + newLine + longText else title
        }
    }
    val alarmText = when {
        current == null -> "Loading..."
        current.reminderTime > 0 -> {
            val time = current.reminderTime
            DateFormat.getLongDateFormat(context).format(time) + " " +
                DateFormat.getTimeFormat(context).format(time)
        }
        else -> context.getString(R.string.no_alarm)
    }

    fun copyText() {
        if (displayText.isEmpty()) {
            return
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (clipboard != null) {
            clipboard.setPrimaryClip(
                ClipData.newPlainText(context.getString(R.string.app_name), displayText)
            )
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
        }
    }

    fun startDone() {
        if (donePending) {
            return
        }
        if (current == null) {
            onClose()
            return
        }
        donePending = true
        onDismiss()
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.deleted_item),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                donePending = false
                onUndo()
            } else {
                onTimeout()
            }
        }
    }

    val rootModifier = if (android.os.Build.VERSION.SDK_INT >= 35) {
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars)
    } else {
        Modifier.fillMaxWidth()
    }

    Box(modifier = rootModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 15.dp)
        ) {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(primaryColor),
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                actions = {
                    if (historyVisible) {
                        IconButton(onClick = onHistory) {
                            Icon(
                                painter = painterResource(R.drawable.ic_action_action_history),
                                contentDescription = stringResource(R.string.menu_history),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_menu_moreoverflow_normal_holo_dark),
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (current != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (pinned) R.string.unpin_reminder else R.string.pin_reminder
                                        )
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    val newPinned = onTogglePin()
                                    if (newPinned != null) {
                                        pinned = newPinned
                                    }
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_settings)) },
                            onClick = {
                                menuExpanded = false
                                onSettings()
                            }
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, start = 15.dp, end = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LinkifiedText(
                    text = displayText,
                    textColor = textColor,
                    linkColor = linkColor,
                    fontWeight = FontWeight.Medium,
                    onLongClick = { copyText() }
                )
            }

            Box(
                modifier = Modifier
                    .padding(start = 30.dp, end = 30.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(DIVIDER_COLOR))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(alarmIcon),
                    contentDescription = null,
                    tint = Color.Unspecified
                )
                Text(
                    text = alarmText,
                    color = textColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Light
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 15.dp, top = 30.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailActionButton(
                    iconRes = backIcon,
                    contentDescription = stringResource(R.string.close),
                    onClick = onClose,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(48.dp)
                        .background(Color(BUTTON_DIVIDER_COLOR))
                )
                DetailActionButton(
                    iconRes = editIcon,
                    contentDescription = stringResource(R.string.edit),
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(48.dp)
                        .background(Color(BUTTON_DIVIDER_COLOR))
                )
                DetailActionButton(
                    iconRes = doneIcon,
                    contentDescription = stringResource(R.string.done),
                    onClick = { startDone() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun DetailActionButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.Unspecified
        )
    }
}

@Composable
private fun LinkifiedText(
    text: String,
    textColor: Color,
    linkColor: Color,
    fontWeight: FontWeight,
    onLongClick: () -> Unit
) {
    val annotated = remember(text, linkColor) { linkify(text, linkColor) }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val uriHandler = LocalUriHandler.current

    Text(
        text = annotated,
        color = textColor,
        fontSize = 16.sp,
        fontWeight = fontWeight,
        modifier = Modifier.pointerInput(annotated) {
            detectTapGestures(
                onTap = { position ->
                    val layout = layoutResult ?: return@detectTapGestures
                    val offset = layout.getOffsetForPosition(position)
                    annotated.getStringAnnotations(LINK_TAG, offset, offset)
                        .firstOrNull()
                        ?.let { uriHandler.openUri(it.item) }
                },
                onLongPress = { onLongClick() }
            )
        },
        onTextLayout = { layoutResult = it }
    )
}

@Suppress("DEPRECATION")
private fun linkify(text: String, linkColor: Color): AnnotatedString {
    val spannable = SpannableString(text)
    Linkify.addLinks(spannable, Linkify.ALL)
    val builder = AnnotatedString.Builder(text)
    for (span in spannable.getSpans(0, spannable.length, URLSpan::class.java)) {
        val start = spannable.getSpanStart(span)
        val end = spannable.getSpanEnd(span)
        if (start >= 0 && end > start) {
            builder.addStringAnnotation(LINK_TAG, span.url, start, end)
            builder.addStyle(
                SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                start,
                end
            )
        }
    }
    return builder.toAnnotatedString()
}
