package com.icechen1.notable.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.icechen1.notable.library.utils.NotificationItem

private const val SELECTED_BACKGROUND = 0x308E8E8E
private const val DIVIDER_COLOR = 0x4C909090
private val FALLBACK_PRIMARY = 0xFF0099CC.toInt()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    initialText: String,
    initialIcon: String,
    darkTheme: Boolean,
    historyVisible: Boolean,
    voiceAvailable: Boolean,
    allowLongClickSave: Boolean,
    voiceResult: String?,
    onVoiceResultHandled: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onVoice: () -> Unit,
    onSave: (text: String, icon: String) -> Unit,
    onSaveAndStay: (text: String, icon: String) -> Unit
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var text by rememberSaveable { mutableStateOf(initialText) }
    var icon by rememberSaveable { mutableStateOf(initialIcon) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    LaunchedEffect(voiceResult) {
        if (voiceResult != null) {
            text = voiceResult
            onVoiceResultHandled()
        }
    }

    val primaryColor = Color(themeColor(context, androidx.appcompat.R.attr.colorPrimary, FALLBACK_PRIMARY))
    val textColor = Color(
        themeColor(
            context,
            android.R.attr.textColorPrimary,
            if (darkTheme) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        )
    )
    val hintColor = Color(themeColor(context, R.attr.colorHint, 0xFF696969.toInt()))
    val sendIcon = themeDrawable(context, R.attr.ic_send, R.drawable.ic_send_holo_light)
    val sendDisabledIcon =
        themeDrawable(context, R.attr.ic_send_disabled, R.drawable.ic_send_disabled_holo_light)
    val micIcon = themeDrawable(context, R.attr.ic_mic, R.drawable.ic_action_av_mic_light)
    val overflowIcon = themeDrawable(
        context,
        R.attr.ic_menu_moreoverflow,
        R.drawable.ic_menu_moreoverflow_normal_holo_dark
    )

    val hasText = text.isNotEmpty()
    val showVoice = voiceAvailable && !hasText

    val rootModifier = if (android.os.Build.VERSION.SDK_INT >= 35) {
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars)
    } else {
        Modifier.fillMaxWidth()
    }

    Column(
        modifier = rootModifier.padding(bottom = 15.dp)
    ) {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name)) },
            modifier = Modifier
                .fillMaxWidth()
                .shadow(2.dp),
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = primaryColor,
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
                        text = { Text(stringResource(R.string.menu_settings)) },
                        onClick = {
                            menuExpanded = false
                            onSettings()
                        }
                    )
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 15.dp, top = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CheckmarkButton(
                iconRes = R.drawable.ic_checkmark_gray,
                contentDescription = stringResource(R.string.color_gray),
                selected = icon == NotificationItem.CHECKMARK_GRAY,
                onClick = { icon = NotificationItem.CHECKMARK_GRAY },
                modifier = Modifier.weight(1f)
            )
            CheckmarkButton(
                iconRes = R.drawable.ic_checkmark_green,
                contentDescription = stringResource(R.string.color_green),
                selected = icon == NotificationItem.CHECKMARK_GREEN,
                onClick = { icon = NotificationItem.CHECKMARK_GREEN },
                modifier = Modifier.weight(1f)
            )
            CheckmarkButton(
                iconRes = R.drawable.ic_checkmark_orange,
                contentDescription = stringResource(R.string.color_orange),
                selected = icon == NotificationItem.CHECKMARK_ORANGE,
                onClick = { icon = NotificationItem.CHECKMARK_ORANGE },
                modifier = Modifier.weight(1f)
            )
            CheckmarkButton(
                iconRes = R.drawable.ic_checkmark_red,
                contentDescription = stringResource(R.string.color_red),
                selected = icon == NotificationItem.CHECKMARK_RED,
                onClick = { icon = NotificationItem.CHECKMARK_RED },
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .padding(start = 30.dp, end = 30.dp, top = 5.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(DIVIDER_COLOR))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 15.dp, top = 15.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(7.dp)
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(
                        color = textColor,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Light
                    ),
                    cursorBrush = SolidColor(primaryColor),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    decorationBox = { innerTextField ->
                        Box {
                            if (text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.hint2),
                                    color = hintColor,
                                    fontSize = 18.sp,
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Light
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (showVoice) {
                    IconButton(
                        onClick = onVoice,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(
                            painter = painterResource(micIcon),
                            contentDescription = stringResource(R.string.voice_input),
                            tint = Color.Unspecified
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .padding(8.dp)
                    .combinedClickable(
                        enabled = hasText,
                        onClick = { onSave(text, icon) },
                        onLongClick = if (allowLongClickSave) {
                            {
                                onSaveAndStay(text, icon)
                                text = ""
                            }
                        } else {
                            null
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(if (hasText) sendIcon else sendDisabledIcon),
                    contentDescription = stringResource(R.string.add)
                )
            }
        }
    }
}

@Composable
private fun CheckmarkButton(
    iconRes: Int,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) Color(SELECTED_BACKGROUND) else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = contentDescription
        )
    }
}
