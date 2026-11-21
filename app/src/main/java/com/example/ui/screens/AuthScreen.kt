package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun AuthScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    onGoogleSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Stylized Vizmo Eye + Play Emblem
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(VizmoSurfaceElevated, Color(0xFF1F140E))
                        )
                    )
                    .border(1.5.dp, VizmoOrange.copy(alpha = 0.48f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(56.dp)) {
                    val w = size.width
                    val h = size.height
                    val eyePath = Path().apply {
                        moveTo(w * 0.08f, h * 0.5f)
                        quadraticTo(w * 0.5f, h * 0.14f, w * 0.92f, h * 0.5f)
                        quadraticTo(w * 0.5f, h * 0.86f, w * 0.08f, h * 0.5f)
                        close()
                    }
                    drawPath(
                        path = eyePath,
                        brush = Brush.linearGradient(listOf(VizmoOrange, VizmoOrangeLight)),
                        style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = VizmoOrange,
                        radius = w * 0.19f,
                        center = Offset(w * 0.5f, h * 0.5f)
                    )
                    val playPath = Path().apply {
                        moveTo(w * 0.45f, h * 0.40f)
                        lineTo(w * 0.61f, h * 0.50f)
                        lineTo(w * 0.45f, h * 0.60f)
                        close()
                    }
                    drawPath(path = playPath, color = Color.White)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Vizmo",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 34.sp,
                    color = VizmoOrange
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Watch, Enjoy Shorts, and Create with One Account",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sign in securely with your Google account to stream, create, and sync across devices.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 19.sp
                    ),
                    textAlign = TextAlign.Center
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VizmoLiveRed.copy(alpha = 0.16f))
                            .border(1.dp, VizmoLiveRed.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("auth_error_banner"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Google Sign-In Error",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color(0xFFFFB4AB),
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White,
                                lineHeight = 18.sp
                            ),
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Unified Experience Feature Summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UnifiedAuthFeatureRow(
                    icon = Icons.Filled.PlayCircle,
                    title = "Instant Streaming & Sync",
                    detail = "Sync Subscriptions, Watch Later, likes & comments across devices"
                )
                UnifiedAuthFeatureRow(
                    icon = Icons.Filled.Bolt,
                    title = "Vertical 9:16 Shorts",
                    detail = "Swipe seamlessly through high-definition Shorts reels"
                )
                UnifiedAuthFeatureRow(
                    icon = Icons.Filled.VideoCall,
                    title = "Creator Studio & AdMob Earnings",
                    detail = "Customize channel branding & track 70/30 or 65/35 payouts"
                )
            }

            Button(
                onClick = onGoogleSignInClick,
                enabled = !isSigningIn,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White,
                    disabledContainerColor = VizmoSurface
                ),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isSigningIn) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Signing in with Google...",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = "Google Sign-In",
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Continue with Google",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedAuthFeatureRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VizmoOrange,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary)
            )
        }
    }
}
