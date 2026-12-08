package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoInfoBlue
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

enum class ChannelContentTab(val label: String) {
    VIDEOS("Videos"),
    SHORTS("Shorts"),
    LIVE("Live"),
    PLAYLISTS("Playlists"),
    POSTS("Posts")
}

enum class ChannelSortOption(val label: String) {
    LATEST("Latest"),
    POPULAR("Popular"),
    OLDEST("Oldest")
}

@Composable
fun ChannelHeaderSection(
    channelName: String,
    handle: String,
    subscriberCountLabel: String,
    bio: String,
    externalLink: String,
    avatarInitials: String,
    avatarPhotoUri: String?,
    coverPhotoUri: String?,
    avatarColorHex: Long,
    isVerified: Boolean,
    totalViewsLabel: String,
    totalUploadsCount: Int,
    onExternalLinkClick: () -> Unit,
    onShareChannelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAboutModal by remember { mutableStateOf(false) }
    val resolvedBio = bio.trim().ifBlank {
        "Welcome to $channelName on Vizmo. Watch videos, Shorts, and live streams."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_header_section")
    ) {
        // 1. Full-width Channel Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(108.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF1A1D24),
                            Color(avatarColorHex).copy(alpha = 0.85f),
                            VizmoOrange
                        )
                    )
                )
                .testTag("channel_cover_banner")
        ) {
            if (!coverPhotoUri.isNullOrBlank()) {
                AsyncImage(
                    model = coverPhotoUri,
                    contentDescription = "$channelName channel banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Clean subtle watermark branding when no custom banner uploaded
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = channelName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = handle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White.copy(alpha = 0.82f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Circular Avatar on Left + Channel Name, @handle, Subscriber count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(VizmoOrangeLight, Color(avatarColorHex))
                        )
                    )
                    .border(1.5.dp, VizmoDivider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = avatarInitials,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    color = Color.White
                )
                if (!avatarPhotoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarPhotoUri,
                        contentDescription = "$channelName avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = channelName,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = VizmoTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isVerified) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Verified channel",
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = handle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = "$subscriberCountLabel · $totalUploadsCount video${if (totalUploadsCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 3. Short Bio with "...more" expandable modal
        val shortBioPreview = remember(resolvedBio) {
            if (resolvedBio.length > 90) resolvedBio.take(86).trimEnd() else resolvedBio
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showAboutModal = true }
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("channel_bio_more_trigger"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildAnnotatedString {
                    append(shortBioPreview)
                    append(" ")
                    withStyle(
                        SpanStyle(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append("...more")
                    }
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 18.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // 4. External Link below Bio
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onExternalLinkClick)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("channel_external_link_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = "Channel link",
                tint = VizmoTextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = externalLink,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoInfoBlue,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showAboutModal) {
        ChannelAboutModalSheet(
            channelName = channelName,
            handle = handle,
            bio = resolvedBio,
            externalLink = externalLink,
            subscriberCountLabel = subscriberCountLabel,
            totalViewsLabel = totalViewsLabel,
            totalUploadsCount = totalUploadsCount,
            onLinkClick = onExternalLinkClick,
            onShareClick = {
                showAboutModal = false
                onShareChannelClick()
            },
            onDismiss = { showAboutModal = false }
        )
    }
}

@Composable
fun ChannelPrimaryActionRow(
    onMonetizationClick: () -> Unit,
    onEditChannelClick: () -> Unit,
    onCommunityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Side-by-side pill-shaped buttons: "Monetization" (Creator Studio Hub) and "Edit Channel"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChannelActionPillButton(
                label = "Monetization",
                icon = Icons.Outlined.MonetizationOn,
                onClick = onMonetizationClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("channel_action_monetization")
            )
            ChannelActionPillButton(
                label = "Edit Channel",
                icon = Icons.Outlined.Edit,
                onClick = onEditChannelClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("channel_action_edit_channel")
            )
        }

        // Full-width "Community" button right below them
        ChannelActionPillButton(
            label = "Community",
            icon = Icons.Outlined.Forum,
            isProminent = true,
            onClick = onCommunityClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("channel_action_community")
        )
    }
}

@Composable
private fun ChannelActionPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isProminent: Boolean = false,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isProminent) VizmoTextPrimary else VizmoChipSurface,
            contentColor = if (isProminent) Color.White else VizmoTextPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = modifier.height(42.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ChannelContentTabBar(
    selectedTab: ChannelContentTab,
    onSelectTab: (ChannelContentTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = ChannelContentTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    ScrollableTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = VizmoBackground,
        contentColor = VizmoTextPrimary,
        edgePadding = 12.dp,
        divider = { HorizontalDivider(thickness = 0.75.dp, color = VizmoDivider) },
        indicator = { tabPositions ->
            if (selectedIndex < tabPositions.size) {
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedIndex]),
                    height = 2.5.dp,
                    color = VizmoTextPrimary
                )
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("channel_content_tabs")
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == selectedTab
            Tab(
                selected = isSelected,
                onClick = { onSelectTab(tab) },
                modifier = Modifier.testTag("channel_tab_${tab.name.lowercase()}"),
                text = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (isSelected) VizmoTextPrimary else VizmoTextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            )
        }
    }
}

@Composable
fun ChannelSortAndFilterChipRow(
    selectedSort: ChannelSortOption,
    onSelectSort: (ChannelSortOption) -> Unit,
    filterChips: List<String>,
    selectedFilter: String?,
    onSelectFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortDropdown by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // "Latest" dropdown chip
        Box {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(VizmoTextPrimary)
                    .clickable { showSortDropdown = true }
                    .padding(start = 12.dp, end = 6.dp)
                    .testTag("filter_chip_sort_dropdown"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = selectedSort.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Sort options",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = showSortDropdown,
                onDismissRequest = { showSortDropdown = false },
                containerColor = VizmoSurfaceElevated
            ) {
                ChannelSortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = VizmoTextPrimary,
                                fontWeight = if (option == selectedSort) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        trailingIcon = if (option == selectedSort) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = VizmoOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            onSelectSort(option)
                            showSortDropdown = false
                        }
                    )
                }
            }
        }

        // Status filter chips (e.g., Public, Private / Unlisted)
        filterChips.forEach { chipLabel ->
            val isSelected = selectedFilter == chipLabel
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) VizmoTextPrimary else VizmoChipSurface)
                    .clickable {
                        onSelectFilter(if (isSelected) null else chipLabel)
                    }
                    .padding(horizontal = 14.dp)
                    .testTag("filter_chip_${chipLabel.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (isSelected) Color.White else VizmoTextPrimary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelAboutModalSheet(
    channelName: String,
    handle: String,
    bio: String,
    externalLink: String,
    subscriberCountLabel: String,
    totalViewsLabel: String,
    totalUploadsCount: Int,
    onLinkClick: () -> Unit,
    onShareClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoBackground,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("channel_about_modal"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "About $channelName",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close About",
                        tint = VizmoTextSecondary
                    )
                }
            }

            HorizontalDivider(color = VizmoDivider)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Description",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = VizmoTextPrimary,
                        lineHeight = 20.sp
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Links",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VizmoSurface)
                        .clickable(onClick = onLinkClick)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = null,
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = externalLink,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = VizmoInfoBlue,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "More info",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                AboutInfoRow(icon = Icons.Outlined.Info, text = "Channel handle: $handle")
                AboutInfoRow(icon = Icons.Outlined.VideoLibrary, text = "$totalUploadsCount published videos & Shorts")
                AboutInfoRow(icon = Icons.Outlined.TrendingUp, text = "$totalViewsLabel total views · $subscriberCountLabel")
            }

            Button(
                onClick = onShareClick,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoChipSurface,
                    contentColor = VizmoTextPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Share channel",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VizmoTextSecondary,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = VizmoTextPrimary
        )
    }
}
