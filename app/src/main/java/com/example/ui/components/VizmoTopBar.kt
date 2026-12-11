package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuOpen
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun VizmoTopBar(
    isSearchActive: Boolean,
    searchQuery: String,
    unreadNotificationsCount: Int,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNotificationsClick: () -> Unit,
    onCastClick: () -> Unit,
    onLogoClick: () -> Unit,
    showSidebarToggle: Boolean = false,
    isSidebarExpanded: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    maxContentWidth: Dp = 1440.dp,
    isTvMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(50f)
            .clipToBounds(),
        color = VizmoBackground,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(if (isTvMode) 64.dp else 56.dp)
                .padding(horizontal = if (isTvMode) 24.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
        AnimatedContent(
            targetState = isSearchActive,
            label = "TopBarSearchTransition",
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxWidth()
        ) { searching ->
            if (searching) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            onSearchToggle(false)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("search_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Exit search",
                            tint = VizmoTextPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(21.dp))
                            .background(VizmoChipSurface)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search videos, keywords, @handle...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VizmoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            cursorBrush = SolidColor(VizmoOrange),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = VizmoTextPrimary,
                                fontSize = 15.sp
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { keyboardController?.hide() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .testTag("search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = VizmoTextPrimary
                            )
                        }
                    }
                }
            }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showSidebarToggle) {
                            IconButton(
                                onClick = onToggleSidebar,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvMode,
                                        onActivate = onToggleSidebar
                                    )
                                    .testTag("sidebar_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isSidebarExpanded) Icons.Filled.MenuOpen else Icons.Filled.Menu,
                                    contentDescription = if (isSidebarExpanded) "Collapse sidebar" else "Expand sidebar",
                                    tint = VizmoTextPrimary,
                                    modifier = Modifier.size(if (isTvMode) 26.dp else 24.dp)
                                )
                            }
                        }

                        // Brand Logo: Crisp solid White (#FFFFFF) rounded badge behind orange-and-black Vizmo logo + wordmark
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .vizmoFocusHighlight(
                                    shape = RoundedCornerShape(12.dp),
                                    isTvMode = isTvMode,
                                    onActivate = onLogoClick
                                )
                                .clickable(onClick = onLogoClick)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("vizmo_brand_logo")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isTvMode) 42.dp else 38.dp)
                                    .shadow(
                                        elevation = 2.dp,
                                        shape = RoundedCornerShape(11.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.12f),
                                        spotColor = Color.Black.copy(alpha = 0.12f)
                                    )
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color.White)
                                    .border(1.dp, VizmoDivider, RoundedCornerShape(11.dp))
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.vizmo_icon_fg),
                                    contentDescription = "Vizmo Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.app_name),
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isTvMode) 26.sp else 23.sp,
                                letterSpacing = (-0.6).sp,
                                color = VizmoTextPrimary
                            )
                        }
                    }

                    // Right action icons: Cast, Notification Bell, Search
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isTvMode) 8.dp else 2.dp)
                    ) {
                        IconButton(
                            onClick = onCastClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .vizmoFocusHighlight(
                                    shape = CircleShape,
                                    isTvMode = isTvMode,
                                    onActivate = onCastClick
                                )
                                .testTag("cast_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Cast,
                                contentDescription = "Cast to screen",
                                tint = VizmoTextPrimary,
                                modifier = Modifier.size(if (isTvMode) 26.dp else 23.dp)
                            )
                        }

                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onNotificationsClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvMode,
                                        onActivate = onNotificationsClick
                                    )
                                    .testTag("notifications_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "Notifications",
                                    tint = VizmoTextPrimary,
                                    modifier = Modifier.size(if (isTvMode) 27.dp else 24.dp)
                                )
                            }
                            if (unreadNotificationsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-8).dp, y = 9.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(VizmoOrange),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unreadNotificationsCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { onSearchToggle(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .vizmoFocusHighlight(
                                    shape = CircleShape,
                                    isTvMode = isTvMode,
                                    onActivate = { onSearchToggle(true) }
                                )
                                .testTag("search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Search",
                                tint = VizmoTextPrimary,
                                modifier = Modifier.size(if (isTvMode) 28.dp else 25.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = VizmoDivider,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        }
    }
}

@Composable
fun VizmoLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRoundRect(
            color = VizmoOrange,
            cornerRadius = CornerRadius(size.height * 0.28f, size.height * 0.28f)
        )
        val triangleWidth = size.width * 0.34f
        val triangleHeight = size.height * 0.50f
        val cx = size.width * 0.52f
        val cy = size.height * 0.50f
        val playPath = Path().apply {
            moveTo(cx - triangleWidth * 0.45f, cy - triangleHeight * 0.5f)
            lineTo(cx + triangleWidth * 0.55f, cy)
            lineTo(cx - triangleWidth * 0.45f, cy + triangleHeight * 0.5f)
            close()
        }
        drawPath(path = playPath, color = Color.White)
    }
}
