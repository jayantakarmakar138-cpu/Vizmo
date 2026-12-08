package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary

enum class SubscribeButtonStyle {
    PLAYER_ORANGE,
    CHANNEL_SOLID,
    SHORTS_OVERLAY
}

/**
 * Real-time Subscribe / Subscribed control with an immediate, accessible Unsubscribe menu.
 * - Unsubscribed: single tap subscribes immediately with atomic Firestore counter update.
 * - Subscribed: displays "Subscribed" with bell & chevron; tapping reveals an immediate
 *   "Unsubscribe" action so viewers can unfollow anytime without accidental taps.
 */
@Composable
fun SubscribeControlButton(
    isSubscribed: Boolean,
    channelName: String,
    onToggleSubscribe: () -> Unit,
    modifier: Modifier = Modifier,
    style: SubscribeButtonStyle = SubscribeButtonStyle.PLAYER_ORANGE,
    testTagPrefix: String = "subscribe_control"
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val containerColor = when {
        isSubscribed && style == SubscribeButtonStyle.SHORTS_OVERLAY -> Color.Black.copy(alpha = 0.65f)
        isSubscribed -> VizmoChipSurface
        style == SubscribeButtonStyle.CHANNEL_SOLID -> VizmoTextPrimary
        else -> VizmoOrange
    }
    val contentColor = when {
        style == SubscribeButtonStyle.SHORTS_OVERLAY -> Color.White
        isSubscribed -> VizmoTextPrimary
        else -> Color.White
    }
    val borderColor = when {
        isSubscribed && style == SubscribeButtonStyle.SHORTS_OVERLAY -> Color.White.copy(alpha = 0.42f)
        isSubscribed -> VizmoOrange.copy(alpha = 0.60f)
        else -> Color.Transparent
    }
    val shape = RoundedCornerShape(999.dp)

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(shape)
                .background(containerColor)
                .then(
                    if (borderColor != Color.Transparent) {
                        Modifier.border(width = 1.dp, color = borderColor, shape = shape)
                    } else Modifier
                )
                .clickable {
                    if (isSubscribed) {
                        menuExpanded = true
                    } else {
                        onToggleSubscribe()
                    }
                }
                .padding(
                    horizontal = if (style == SubscribeButtonStyle.SHORTS_OVERLAY) 12.dp else 14.dp,
                    vertical = if (style == SubscribeButtonStyle.SHORTS_OVERLAY) 8.dp else 10.dp
                )
                .testTag(testTagPrefix),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            if (isSubscribed) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = "Subscribed to $channelName",
                    tint = if (style == SubscribeButtonStyle.SHORTS_OVERLAY) Color.White else VizmoOrange,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = if (isSubscribed) "Subscribed" else "Subscribe",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            if (isSubscribed) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Subscription options",
                    tint = contentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = VizmoSurfaceElevated
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Unsubscribe",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = "Unsubscribe from $channelName",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleSubscribe()
                },
                modifier = Modifier.testTag("${testTagPrefix}_unsubscribe_option")
            )
        }
    }
}
