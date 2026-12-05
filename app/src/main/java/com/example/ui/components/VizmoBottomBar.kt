package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.VizmoTab
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun VizmoBottomBar(
    activeTab: VizmoTab,
    userInitials: String,
    hasSubscriptionUpdates: Boolean,
    onTabSelected: (VizmoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(50f)
            .clipToBounds(),
        color = VizmoBackground,
        shadowElevation = 8.dp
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
                        .widthIn(max = 580.dp)
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                // 1. Home
                BottomNavTabItem(
                    label = VizmoTab.HOME.label,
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
                    label = VizmoTab.SHORTS.label,
                    selected = activeTab == VizmoTab.SHORTS,
                    selectedIcon = Icons.Filled.Bolt,
                    unselectedIcon = Icons.Outlined.Bolt,
                    onClick = { onTabSelected(VizmoTab.SHORTS) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("nav_shorts")
                )

                // 3. Create / Upload (Prominent central floating orange '+' button)
                Box(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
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
                        .size(44.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = VizmoOrange,
                            spotColor = VizmoOrange
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(VizmoOrangeLight, VizmoOrange)
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create or upload video",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // 4. Subscriptions
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                BottomNavTabItem(
                    label = VizmoTab.SUBSCRIPTIONS.label,
                    selected = activeTab == VizmoTab.SUBSCRIPTIONS,
                    selectedIcon = Icons.Filled.Subscriptions,
                    unselectedIcon = Icons.Outlined.Subscriptions,
                    onClick = { onTabSelected(VizmoTab.SUBSCRIPTIONS) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .testTag("nav_subscriptions")
                )
                if (hasSubscriptionUpdates && activeTab != VizmoTab.SUBSCRIPTIONS) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = 12.dp, y = 8.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange)
                    )
                }
            }

            // 5. You / Profile
            val isYouSelected = activeTab == VizmoTab.YOU
            Column(
                modifier = Modifier
                    .weight(0.8f)
                    .fillMaxHeight()
                    .minimumInteractiveComponentSize()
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
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isYouSelected) VizmoOrange else VizmoTextPrimary)
                        .then(
                            if (isYouSelected) {
                                Modifier.border(1.5.dp, VizmoOrange.copy(alpha = 0.35f), CircleShape)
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
                            )
                        )
                    } else {
                        Icon(
                            imageVector = if (isYouSelected) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "You",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = VizmoTab.YOU.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = (-0.4).sp,
                        fontWeight = if (isYouSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isYouSelected) VizmoOrange else VizmoTextSecondary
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
    hasSubscriptionUpdates: Boolean,
    onTabSelected: (VizmoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .zIndex(50f)
            .clipToBounds(),
        color = VizmoBackground,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("vizmo_navigation_rail")
        ) {
        Column(
            modifier = Modifier
                .width(84.dp)
                .fillMaxHeight()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RailNavTabItem(
                label = VizmoTab.HOME.label,
                selected = activeTab == VizmoTab.HOME,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                onClick = { onTabSelected(VizmoTab.HOME) },
                modifier = Modifier.testTag("nav_home")
            )

            RailNavTabItem(
                label = VizmoTab.SHORTS.label,
                selected = activeTab == VizmoTab.SHORTS,
                selectedIcon = Icons.Filled.Bolt,
                unselectedIcon = Icons.Outlined.Bolt,
                onClick = { onTabSelected(VizmoTab.SHORTS) },
                modifier = Modifier.testTag("nav_shorts")
            )

            // Prominent orange Create / Upload button
            Box(
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .minimumInteractiveComponentSize()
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
                        .size(46.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = VizmoOrange,
                            spotColor = VizmoOrange
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(VizmoOrangeLight, VizmoOrange)
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Create or upload video",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Box(contentAlignment = Alignment.Center) {
                RailNavTabItem(
                    label = "Subs",
                    selected = activeTab == VizmoTab.SUBSCRIPTIONS,
                    selectedIcon = Icons.Filled.Subscriptions,
                    unselectedIcon = Icons.Outlined.Subscriptions,
                    onClick = { onTabSelected(VizmoTab.SUBSCRIPTIONS) },
                    modifier = Modifier.testTag("nav_subscriptions")
                )
                if (hasSubscriptionUpdates && activeTab != VizmoTab.SUBSCRIPTIONS) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-10).dp, y = 8.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange)
                    )
                }
            }

            val isYouSelected = activeTab == VizmoTab.YOU
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isYouSelected) VizmoOrange.copy(alpha = 0.14f) else Color.Transparent)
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
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (isYouSelected) VizmoOrange else VizmoTextPrimary)
                        .then(
                            if (isYouSelected) {
                                Modifier.border(1.5.dp, VizmoOrange.copy(alpha = 0.35f), CircleShape)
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
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    } else {
                        Icon(
                            imageVector = if (isYouSelected) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "You",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = VizmoTab.YOU.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = if (isYouSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isYouSelected) VizmoOrange else VizmoTextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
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
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = if (selected) VizmoOrange else VizmoTextPrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) VizmoOrange else VizmoTextSecondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BottomNavTabItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 28.dp),
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = if (selected) VizmoOrange else VizmoTextPrimary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) VizmoOrange else VizmoTextSecondary
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
