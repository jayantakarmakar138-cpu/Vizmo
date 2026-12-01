package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VizmoSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alphaAnim = remember { Animatable(0.92f) }
    val scaleAnim = remember { Animatable(0.94f) }
    val glowAlphaAnim = remember { Animatable(0.14f) }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
        launch {
            glowAlphaAnim.animateTo(
                targetValue = 0.28f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
        // Fast ~1.1s branded launch before smoothly revealing Auth or Home (total < 1.5s)
        delay(1100L)
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("vizmo_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle ambient orange aura behind the animated logo
        Canvas(
            modifier = Modifier
                .size(260.dp)
                .graphicsLayer { alpha = glowAlphaAnim.value }
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VizmoOrange.copy(alpha = 0.55f),
                        VizmoOrange.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.5f
                )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                alpha = alphaAnim.value
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
            }
        ) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(32.dp),
                        ambientColor = Color.Black.copy(alpha = 0.10f),
                        spotColor = VizmoOrange.copy(alpha = 0.16f)
                    )
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color.White)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(32.dp))
                    .padding(12.dp)
                    .testTag("splash_brand_logo"),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.vizmo_icon_fg),
                    contentDescription = "Vizmo Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(id = R.string.app_name),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 34.sp,
                letterSpacing = (-0.8).sp,
                color = VizmoTextPrimary,
                modifier = Modifier.testTag("splash_brand_name")
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Stream · Watch · Create",
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 0.8.sp,
                color = VizmoTextSecondary
            )
        }
    }
}

/**
 * Custom vector rendering of the Vizmo brand mark:
 * an orange-amber stylized 'V' + eye silhouette combined with a centered play button iris.
 */
@Composable
fun VizmoEyePlayLogo(
    modifier: Modifier = Modifier,
    playCutoutColor: Color = Color.White
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val brandGradient = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFF4D26),
                Color(0xFFFF6600),
                Color(0xFFFFB03A)
            ),
            start = Offset(w * 0.1f, h * 0.8f),
            end = Offset(w * 0.92f, h * 0.15f)
        )

        // Left sweeping 'V' wing flowing into the lower eyelid curve
        val vWingAndLowerLid = Path().apply {
            moveTo(w * 0.16f, h * 0.16f)
            lineTo(w * 0.34f, h * 0.16f)
            cubicTo(
                w * 0.40f, h * 0.34f,
                w * 0.44f, h * 0.48f,
                w * 0.47f, h * 0.56f
            )
            // Sweep right along the upper-inner V join
            cubicTo(
                w * 0.54f, h * 0.43f,
                w * 0.67f, h * 0.38f,
                w * 0.82f, h * 0.46f
            )
            // Outer right corner of the eye
            cubicTo(
                w * 0.88f, h * 0.50f,
                w * 0.92f, h * 0.56f,
                w * 0.94f, h * 0.60f
            )
            // Sweeping lower eyelid back left into tail flourish
            cubicTo(
                w * 0.78f, h * 0.84f,
                w * 0.50f, h * 0.88f,
                w * 0.28f, h * 0.72f
            )
            cubicTo(
                w * 0.20f, h * 0.66f,
                w * 0.12f, h * 0.66f,
                w * 0.06f, h * 0.68f
            )
            cubicTo(
                w * 0.15f, h * 0.60f,
                w * 0.24f, h * 0.59f,
                w * 0.33f, h * 0.65f
            )
            cubicTo(
                w * 0.48f, h * 0.75f,
                w * 0.72f, h * 0.75f,
                w * 0.85f, h * 0.59f
            )
            cubicTo(
                w * 0.74f, h * 0.48f,
                w * 0.57f, h * 0.47f,
                w * 0.44f, h * 0.63f
            )
            cubicTo(
                w * 0.35f, h * 0.50f,
                w * 0.25f, h * 0.34f,
                w * 0.16f, h * 0.16f
            )
            close()
        }
        drawPath(path = vWingAndLowerLid, brush = brandGradient)

        // Subtle upper-right wing accent completing the 'V' crest
        val rightWingCrest = Path().apply {
            moveTo(w * 0.57f, h * 0.36f)
            cubicTo(
                w * 0.63f, h * 0.26f,
                w * 0.71f, h * 0.18f,
                w * 0.81f, h * 0.16f
            )
            cubicTo(
                w * 0.79f, h * 0.24f,
                w * 0.74f, h * 0.31f,
                w * 0.67f, h * 0.36f
            )
            close()
        }
        drawPath(path = rightWingCrest, brush = brandGradient)

        // Upper eye arch outline
        val upperEyeArch = Path().apply {
            moveTo(w * 0.48f, h * 0.44f)
            cubicTo(
                w * 0.62f, h * 0.35f,
                w * 0.80f, h * 0.41f,
                w * 0.92f, h * 0.59f
            )
        }
        drawPath(
            path = upperEyeArch,
            brush = brandGradient,
            style = Stroke(
                width = w * 0.048f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Eye Iris Circle
        val irisCenter = Offset(w * 0.64f, h * 0.58f)
        val irisRadius = w * 0.135f
        drawCircle(
            brush = brandGradient,
            radius = irisRadius,
            center = irisCenter
        )

        // Play triangle inside the iris
        val triSize = irisRadius * 0.92f
        val playTriangle = Path().apply {
            moveTo(irisCenter.x - triSize * 0.36f, irisCenter.y - triSize * 0.52f)
            lineTo(irisCenter.x + triSize * 0.58f, irisCenter.y)
            lineTo(irisCenter.x - triSize * 0.36f, irisCenter.y + triSize * 0.52f)
            close()
        }
        drawPath(path = playTriangle, color = playCutoutColor)
    }
}
