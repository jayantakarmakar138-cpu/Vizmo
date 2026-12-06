package com.example.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.delay

/**
 * Native/Banner Ad Card served by Vizmo AdNetwork (`vizmo_pub_jfwixlnrtwq`) inside the
 * Vizmo Home video feed (mobile LazyColumn & tablet LazyVerticalGrid).
 */
@Composable
fun VizmoAdNetworkNativeFeedCard(
    campaign: VizmoAdNetworkCampaign,
    slotKey: String,
    onImpression: (VizmoAdNetworkCampaign, String) -> Unit,
    onClick: (VizmoAdNetworkCampaign) -> Unit,
    modifier: Modifier = Modifier,
    isGridCard: Boolean = false
) {
    LaunchedEffect(campaign.campaignId, slotKey) {
        onImpression(campaign, slotKey)
    }

    val shape = RoundedCornerShape(if (isGridCard) 14.dp else 16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isGridCard) 0.dp else 12.dp,
                vertical = if (isGridCard) 0.dp else 8.dp
            )
            .clip(shape)
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoOrange.copy(alpha = 0.28f), shape)
            .clickable { onClick(campaign) }
            .testTag("vizmo_adnetwork_feed_card_${campaign.campaignId}")
    ) {
        // Creative Banner / Hero Visual
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (isGridCard) 16f / 9f else 16f / 8.5f)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1E1712),
                            Color(0xFF141720),
                            Color(0xFF23160E)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (campaign.creativeUrl.isNotBlank()) {
                AsyncImage(
                    model = campaign.creativeUrl,
                    contentDescription = "${campaign.advertiserName} advertisement creative",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange.copy(alpha = 0.16f))
                            .border(1.dp, VizmoOrange.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = campaign.advertiserName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Sponsored disclosure pill top-left
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.74f))
                    .border(0.75.dp, VizmoOrange.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(VizmoOrange)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "AD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp
                        )
                    )
                }
                Text(
                    text = "Vizmo AdNetwork",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        // Metadata + CTA Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = campaign.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = campaign.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 17.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sponsored · ${campaign.advertiserName}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = { onClick(campaign) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("vizmo_adnetwork_feed_cta_${campaign.campaignId}")
                ) {
                    Text(
                        text = campaign.callToAction,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open sponsored link",
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact companion banner served by Vizmo AdNetwork inside the Video Watch Page,
 * rendered alongside or as a smart fallback/rotation with Google AdMob Banner.
 */
@Composable
fun VizmoAdNetworkWatchBanner(
    campaign: VizmoAdNetworkCampaign,
    videoId: String,
    onImpression: (VizmoAdNetworkCampaign, String) -> Unit,
    onClick: (VizmoAdNetworkCampaign) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(campaign.campaignId, videoId) {
        onImpression(campaign, "watch_$videoId")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable { onClick(campaign) }
            .padding(10.dp)
            .testTag("vizmo_adnetwork_watch_banner_${campaign.campaignId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(VizmoSurface),
            contentAlignment = Alignment.Center
        ) {
            if (campaign.creativeUrl.isNotBlank()) {
                AsyncImage(
                    model = campaign.creativeUrl,
                    contentDescription = "${campaign.advertiserName} banner thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(VizmoOrange)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "AD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp
                        )
                    )
                }
                Text(
                    text = "${campaign.advertiserName} · Vizmo AdNetwork",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = campaign.title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = campaign.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = { onClick(campaign) },
            colors = ButtonDefaults.buttonColors(
                containerColor = VizmoOrange,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("vizmo_adnetwork_watch_cta_${campaign.campaignId}")
        ) {
            Text(
                text = campaign.callToAction,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * Full-screen Vizmo AdNetwork Interstitial Overlay used as smart fallback/rotation
 * alongside Google AdMob Interstitials on Video Watch Page & Shorts Intervals.
 */
@Composable
fun VizmoAdNetworkInterstitialOverlay(
    campaign: VizmoAdNetworkCampaign,
    placementLabel: String,
    dedupeKey: String,
    onImpression: (VizmoAdNetworkCampaign, String) -> Unit,
    onClick: (VizmoAdNetworkCampaign) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var secondsRemaining by remember(campaign.campaignId, dedupeKey) { mutableIntStateOf(5) }
    LaunchedEffect(campaign.campaignId, dedupeKey) {
        onImpression(campaign, dedupeKey)
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining -= 1
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.96f))
            .testTag("vizmo_adnetwork_interstitial_${campaign.campaignId}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF19130F), Color(0xFF10131A), Color(0xFF1C120D))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Sponsored Badge + Skip Countdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(VizmoOrange)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "SPONSORED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        )
                    }
                    Text(
                        text = "Vizmo AdNetwork · $placementLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(VizmoSurfaceElevated)
                        .border(1.dp, VizmoOrange.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("vizmo_adnetwork_interstitial_skip"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (secondsRemaining > 0) "Skip ($secondsRemaining)" else "Skip Ad",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Skip advertisement",
                            tint = VizmoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Center Creative Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 18.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .clickable { onClick(campaign) },
                contentAlignment = Alignment.Center
            ) {
                if (campaign.creativeUrl.isNotBlank()) {
                    AsyncImage(
                        model = campaign.creativeUrl,
                        contentDescription = "${campaign.advertiserName} fullscreen creative",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(VizmoOrange.copy(alpha = 0.16f))
                                .border(1.5.dp, VizmoOrange, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = VizmoOrange,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Text(
                            text = campaign.advertiserName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = campaign.description,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = VizmoTextSecondary,
                                lineHeight = 20.sp
                            ),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Bottom Advertiser Headline + Landing URL CTA + Dismiss
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = campaign.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${campaign.advertiserName} · ${campaign.description}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = { onClick(campaign) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("vizmo_adnetwork_interstitial_cta")
                ) {
                    Text(
                        text = campaign.callToAction,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open advertiser landing page",
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedButton(
                    onClick = onDismiss,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VizmoDivider),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vizmo_adnetwork_interstitial_continue")
                ) {
                    Text(
                        text = "Continue Watching",
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
