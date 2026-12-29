package com.instantdocs.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.instantdocs.app.R
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme

private val SplashIconBackground = Color(0xFF121214)
private val SplashIconShape = RoundedCornerShape(22.dp)

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    animateEntrance: Boolean = true,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion

    var revealed by remember { mutableStateOf(!animateEntrance || reduceMotion) }
    LaunchedEffect(animateEntrance, reduceMotion) {
        if (animateEntrance && !reduceMotion) {
            revealed = true
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.94f,
        animationSpec = AppleMotion.standardSpring(),
        label = "splashScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240),
        label = "splashAlpha",
    )

    val wordmark =
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.label)) {
                append("Instant ")
            }
            withStyle(SpanStyle(color = colors.accent)) {
                append("Docs")
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.systemBackground)
                .semantics { contentDescription = "Instant Docs" },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(96.dp)
                        .shadow(elevation = 8.dp, shape = SplashIconShape, clip = false)
                        .clip(SplashIconShape)
                        .background(SplashIconBackground)
                        .border(AppleSpacing.hairline, colors.separator, SplashIconShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = "Instant Docs icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = wordmark,
                style =
                    typography.title1.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                    ),
                maxLines = 1,
            )
        }
    }
}
