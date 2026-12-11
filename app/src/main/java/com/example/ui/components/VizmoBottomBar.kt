package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.data.model.VizmoTab
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

/**
 * Clean 4-item YouTube-style Bottom Navigation Bar:
 * 1. Home
 * 2. Shorts
 * 3. "+" Create button
 * 4. Profile avatar
 * Zero text overflow, crisp active indicators, and proper navigationBarsPadding().
 */
@Composable
fun VizmoBottomBar(
    activeTab: VizmoTab,
    userInitials: String,
    hasSubscriptionUpdates: Boolean = false,
    userAvatarPhotoUri: String? = null,
    onTabSelected: (VizmoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(50f)
            .clipToBounds(),
        color = VizmoBackground,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // 1. Home
                    BottomNavTabItem(
                        label = "Home",
                        selected = activeTab == VizmoTab.HOME,
                        selectedIcon = Icons.Filled.Home,
                        unselectedIcon = Icons.Outlined.Home,
                        onClick = { onTabSelected(VizmoTab.HOME) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_home")
                    )

                    // 2. Shorts
                    BottomNavTabItem(
                        label = "Shorts",
                        selected = activeTab == VizmoTab.SHORTS,
                        selectedIcon = Icons.Filled.Bolt,
                        unselectedIcon = Icons.Outlined.Bolt,
                        onClick = { onTabSelected(VizmoTab.SHORTS) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_shorts")
                    )

                    // 3. "+" Create button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .vizmoFocusHighlight(
                                shape = RoundedCornerShape(14.dp),
                                onActivate = { onTabSelected(VizmoTab.CREATE) }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, radius = 28.dp),
                                onClick = { onTabSelected(VizmoTab.CREATE) }
                            )
                            .testTag("nav_create"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .shadow(
                                    elevation = 4.dp,
                                    shape = CircleShape,
                                    ambientColor = VizmoOrange,
                                    spotColor = VizmoOrange
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(VizmoOrangeLight, VizmoOrange)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Create",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // 4. Subscriptions (view all subscribed channels & open any creator ID)
                    BottomNavTabItem(
                        label = "Subs",
                        selected = activeTab == VizmoTab.SUBSCRIPTIONS,
                        selectedIcon = Icons.Filled.Subscriptions,
                        unselectedIcon = Icons.Outlined.Subscriptions,
                        showBadge = hasSubscriptionUpdates,
                        onClick = { onTabSelected(VizmoTab.SUBSCRIPTIONS) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_subscriptions")
                    )

                    // 5. Profile avatar
                    val isProfileSelected = activeTab == VizmoTab.YOU
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .vizmoFocusHighlight(
                                shape = RoundedCornerShape(12.dp),
                                onActivate = { onTabSelected(VizmoTab.YOU) }
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, radius = 28.dp),
                                onClick = { onTabSelected(VizmoTab.YOU) }
                            )
                            .padding(vertical = 4.dp)
                            .testTag("nav_you"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .background(if (isProfileSelected) VizmoOrange else VizmoTextPrimary)
                                .then(
                                    if (isProfileSelected) {
                                        Modifier.border(1.8.dp, VizmoOrange, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (userInitials.isNotEmpty()) {
                                Text(
                                    text = userInitials,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            } else {
                                Icon(
                                    imageVector = if (isProfileSelected) Icons.Filled.Person else Icons.Outlined.Person,
                                    contentDescription = "Profile",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (!userAvatarPhotoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = userAvatarPhotoUri,
                                    contentDescription = "Profile avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isProfileSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isProfileSelected) VizmoOrange else VizmoTextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VizmoNavigationRail(
    activeTab: VizmoTab,
    userInitials: String,
    hasSubscriptionUpdates: Boolean = false,
    userAvatarPhotoUri: String? = null,
    isExpanded: Boolean = false,
    isTvMode: Boolean = false,
    onToggleExpand: () -> Unit = {},
    onTabSelected: (VizmoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val targetWidth = when {
        isExpanded && isTvMode -> 248.dp
        isExpanded -> 224.dp
        isTvMode -> 88.dp
        else -> 76.dp
    }
    val sidebarWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = tween(durationMillis = 200),
        label = "VizmoSidebarWidth"
    )

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(sidebarWidth)
            .zIndex(50f)
            .clipToBounds(),
        color = VizmoBackground,
        shadowElevation = if (isTvMode) 8.dp else 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("vizmo_navigation_rail")
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp, horizontal = if (isExpanded) 12.dp else 8.dp),
                horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isTvMode) 14.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .vizmoFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            isTvMode = isTvMode,
                            onActivate = onToggleExpand
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = onToggleExpand
                        )
                        .padding(horizontal = if (isExpanded) 12.dp else 4.dp, vertical = 10.dp)
                        .testTag("sidebar_rail_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isExpanded) Arrangement.Start else Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.MenuOpen else Icons.Filled.Menu,
                        contentDescription = if (isExpanded) "Collapse navigation sidebar" else "Expand navigation sidebar",
                        tint = VizmoTextPrimary,
                        modifier = Modifier.size(if (isTvMode) 26.dp else 23.dp)
                    )
                    if (isExpanded) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isTvMode) "Vizmo TV" else "Menu",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (isTvMode) 16.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = VizmoTextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

                RailNavTabItem(
                    label = "Home",
                    selected = activeTab == VizmoTab.HOME,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    isExpanded = isExpanded,
                    isTvMode = isTvMode,
                    onClick = { onTabSelected(VizmoTab.HOME) },
                    modifier = Modifier.testTag("nav_home")
                )

                RailNavTabItem(
                    label = "Shorts",
                    selected = activeTab == VizmoTab.SHORTS,
                    selectedIcon = Icons.Filled.Bolt,
                    unselectedIcon = Icons.Outlined.Bolt,
                    isExpanded = isExpanded,
                    isTvMode = isTvMode,
                    onClick = { onTabSelected(VizmoTab.SHORTS) },
                    modifier = Modifier.testTag("nav_shorts")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .vizmoFocusHighlight(
                            shape = RoundedCornerShape(14.dp),
                            isTvMode = isTvMode,
                            onActivate = { onTabSelected(VizmoTab.CREATE) }
                        )
                        .background(if (isExpanded) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(bounded = true),
                            onClick = { onTabSelected(VizmoTab.CREATE) }
                        )
                        .padding(
                            horizontal = if (isExpanded) 12.dp else 4.dp,
                            vertical = if (isExpanded) 10.dp else 6.dp
                        )
                        .testTag("nav_create"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (isExpanded) Arrangement.Start else Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isExpanded) 32.dp else 42.dp)
                            .shadow(
                                elevation = 5.dp,
                                shape = CircleShape,
                                ambientColor = VizmoOrange,
                                spotColor = VizmoOrange
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(VizmoOrangeLight, VizmoOrange)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create",
                            tint = Color.White,
                            modifier = Modifier.size(if (isExpanded) 20.dp else 24.dp)
                        )
                    }
                    if (isExpanded) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Create",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (isTvMode) 16.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = VizmoOrange
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                RailNavTabItem(
                    label = if (isExpanded) "Subscriptions" else "Subs",
                    selected = activeTab == VizmoTab.SUBSCRIPTIONS,
                    selectedIcon = Icons.Filled.Subscriptions,
                    unselectedIcon = Icons.Outlined.Subscriptions,
                    isExpanded = isExpanded,
                    isTvMode = isTvMode,
                    showBadge = hasSubscriptionUpdates,
                    onClick = { onTabSelected(VizmoTab.SUBSCRIPTIONS) },
                    modifier = Modifier.testTag("nav_subscriptions")
                )

                Spacer(modifier = Modifier.weight(1f))

                val isProfileSelected = activeTab == VizmoTab.YOU
                val profileAvatarBox: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .size(if (isTvMode) 30.dp else 26.dp)
                            .clip(CircleShape)
                            .background(if (isProfileSelected) VizmoOrange else VizmoTextPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userInitials.isNotEmpty()) {
                            Text(
                                text = userInitials,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Icon(
                                imageVector = if (isProfileSelected) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = "Profile",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (!userAvatarPhotoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = userAvatarPhotoUri,
                                contentDescription = "Profile avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .vizmoFocusHighlight(
                                shape = RoundedCornerShape(14.dp),
                                isTvMode = isTvMode,
                                onActivate = { onTabSelected(VizmoTab.YOU) }
                            )
                            .background(if (isProfileSelected) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = { onTabSelected(VizmoTab.YOU) }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("nav_you"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        profileAvatarBox()
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Profile & Studio",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = if (isTvMode) 15.sp else 13.5.sp,
                                fontWeight = if (isProfileSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isProfileSelected) VizmoOrange else VizmoTextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .vizmoFocusHighlight(
                                shape = RoundedCornerShape(14.dp),
                                isTvMode = isTvMode,
                                onActivate = { onTabSelected(VizmoTab.YOU) }
                            )
                            .background(if (isProfileSelected) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                onClick = { onTabSelected(VizmoTab.YOU) }
                            )
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("nav_you"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        profileAvatarBox()
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isTvMode) 12.sp else 11.sp,
                                fontWeight = if (isProfileSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isProfileSelected) VizmoOrange else VizmoTextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            VerticalDivider(thickness = 0.5.dp, color = VizmoDivider)
        }
    }
}

@Composable
private fun RailNavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    isExpanded: Boolean,
    isTvMode: Boolean,
    showBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isExpanded) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .vizmoFocusHighlight(
                    shape = RoundedCornerShape(14.dp),
                    isTvMode = isTvMode,
                    onActivate = onClick
                )
                .background(if (selected) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onClick
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Icon(
                    imageVector = if (selected) selectedIcon else unselectedIcon,
                    contentDescription = label,
                    tint = if (selected) VizmoOrange else VizmoTextPrimary,
                    modifier = Modifier.size(if (isTvMode) 26.dp else 23.dp)
                )
                if (showBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = if (isTvMode) 16.sp else 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) VizmoOrange else VizmoTextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .vizmoFocusHighlight(
                    shape = RoundedCornerShape(14.dp),
                    isTvMode = isTvMode,
                    onActivate = onClick
                )
                .background(if (selected) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onClick
                )
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box {
                Icon(
                    imageVector = if (selected) selectedIcon else unselectedIcon,
                    contentDescription = label,
                    tint = if (selected) VizmoOrange else VizmoTextPrimary,
                    modifier = Modifier.size(if (isTvMode) 26.dp else 24.dp)
                )
                if (showBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (isTvMode) 12.sp else 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) VizmoOrange else VizmoTextSecondary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    showBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .vizmoFocusHighlight(
                shape = RoundedCornerShape(12.dp),
                onActivate = onClick
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 28.dp),
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = if (selected) VizmoOrange else VizmoTextPrimary,
                modifier = Modifier.size(24.dp)
            )
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) VizmoOrange else VizmoTextSecondary
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
