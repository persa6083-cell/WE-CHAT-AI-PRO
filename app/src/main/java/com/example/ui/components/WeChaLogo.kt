package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BrandFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WeChaOrange
import com.example.ui.theme.WeChaOrangeGlow
import com.example.ui.theme.WeChaOrangeSoft

@Composable
fun WeChaGlowingLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    animateGlow: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "logo_glow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    Box(
        modifier = modifier.size(size * if (animateGlow) 1.32f else 1.08f),
        contentAlignment = Alignment.Center
    ) {
        if (animateGlow) {
            Box(
                modifier = Modifier
                    .size(size * 1.24f)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                WeChaOrangeGlow.copy(alpha = 0.65f),
                                WeChaOrangeSoft.copy(alpha = 0.3f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        Image(
            painter = painterResource(id = R.drawable.we_cha_logo_art_1798422339583),
            contentDescription = "شعار WE CHA AI",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    }
}

@Composable
fun WeChaWordmark(
    fontSize: TextUnit = 20.sp,
    modifier: Modifier = Modifier
) {
    // Keep English brand name ordered strictly LTR: "WE CHA" in black, "AI" in warm orange
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = TextPrimary,
                            fontFamily = BrandFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = fontSize,
                            letterSpacing = 0.3.sp
                        )
                    ) {
                        append("WE CHA ")
                    }
                    withStyle(
                        SpanStyle(
                            color = WeChaOrange,
                            fontFamily = BrandFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = fontSize,
                            letterSpacing = 0.3.sp
                        )
                    ) {
                        append("AI")
                    }
                }
            )
        }
    }
}
