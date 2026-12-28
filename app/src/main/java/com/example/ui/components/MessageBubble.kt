package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.app.getCurrentDebugAppCheckToken
import com.example.data.model.MessageRole
import com.example.data.model.UiMessage
import com.example.data.model.WeatherSnapshot
import com.example.ui.theme.BorderGray
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WeChaOrange
import com.example.ui.theme.WeChaOrangeLight
import com.example.ui.theme.WeChaOrangeSoft
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MessageBubble(
    message: UiMessage,
    onCopyText: (String) -> Unit,
    onSaveImage: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onOpenMap: (WeatherSnapshot) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == MessageRole.USER
    val context = LocalContext.current
    val debugAppCheckToken = remember(message.isError, message.text) {
        if (message.isError && message.text.contains("App Check", ignoreCase = true)) {
            getCurrentDebugAppCheckToken(context)
        } else {
            null
        }
    }
    val timeLabel = remember(message.createdAtMillis) {
        SimpleDateFormat("h:mm a", Locale("ar")).format(Date(message.createdAtMillis))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = if (isUser) Arrangement.Start else Arrangement.End
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(WeChaOrange, WeChaOrangeLight)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!message.localImagePath.isNullOrBlank()) {
                        val file = File(message.localImagePath)
                        if (file.exists()) {
                            AsyncImage(
                                model = file,
                                contentDescription = "صورة مرفقة من المستخدم",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onImageClick(message.localImagePath) }
                            )
                        }
                    }
                    Text(
                        text = message.text,
                        color = PureWhite,
                        fontFamily = CairoFontFamily,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.ContentOrRtl)
                    )
                    Text(
                        text = timeLabel,
                        color = PureWhite.copy(alpha = 0.8f),
                        fontFamily = CairoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 520.dp),
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                    color = when {
                        message.isError -> ErrorSoft
                        message.isRefusal -> SoftSurface
                        else -> PureWhite
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            message.isError -> ErrorRed.copy(alpha = 0.3f)
                            else -> BorderGray
                        }
                    ),
                    shadowElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (message.isRefusal) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "حماية الأمان",
                                    tint = WeChaOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "إشعار أمان",
                                    color = WeChaOrange,
                                    fontFamily = CairoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (message.isGeneratingImage) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(WeChaOrangeSoft)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = WeChaOrange,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_generating_image),
                                    color = TextPrimary,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        if (!message.localImagePath.isNullOrBlank()) {
                            val file = File(message.localImagePath)
                            if (file.exists()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onImageClick(message.localImagePath) }
                                ) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = message.imageCaption ?: "صورة مولدة بواسطة WE CHA AI",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(260.dp)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onSaveImage(message.localImagePath) },
                                        modifier = Modifier.testTag("save_generated_image_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = stringResource(R.string.save_image),
                                            tint = WeChaOrange,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.save_image),
                                        color = TextSecondary,
                                        fontFamily = CairoFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        if (message.text.isNotBlank() && !message.isGeneratingImage) {
                            Text(
                                text = message.text.replace("**", ""),
                                color = if (message.isError) ErrorRed else TextPrimary,
                                fontFamily = CairoFontFamily,
                                fontSize = 15.sp,
                                lineHeight = 24.sp,
                                style = androidx.compose.ui.text.TextStyle(textDirection = TextDirection.ContentOrRtl)
                            )
                            if (debugAppCheckToken != null) {
                                OutlinedButton(
                                    onClick = { onCopyText(debugAppCheckToken) },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, WeChaOrange),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = PureWhite,
                                        contentColor = WeChaOrange
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("copy_app_check_token_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "نسخ رمز Debug App Check",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "نسخ رمز Debug App Check",
                                        fontFamily = CairoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        if (message.isStreaming) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = WeChaOrange,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_thinking),
                                    color = TextSecondary,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        message.weatherSnapshot?.let { snap ->
                            InlineWeatherCard(snapshot = snap, onOpenMap = { onOpenMap(snap) })
                        }

                        if (!message.isStreaming && !message.isGeneratingImage && message.text.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onCopyText(message.text) },
                                    modifier = Modifier.testTag("copy_message_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.copy),
                                        tint = TextSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Text(
                                    text = timeLabel,
                                    color = TextSecondary,
                                    fontFamily = CairoFontFamily,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                WeChaGlowingLogo(size = 30.dp, animateGlow = false)
            }
        }
    }
}

@Composable
private fun InlineWeatherCard(
    snapshot: WeatherSnapshot,
    onOpenMap: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = WeChaOrangeSoft,
        border = BorderStroke(1.dp, WeChaOrange.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = WeChaOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = snapshot.cityName,
                        color = TextPrimary,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = WeChaOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "${snapshot.temperatureC.toInt()}°",
                        color = WeChaOrange,
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }
            Text(
                text = snapshot.conditionAr,
                color = TextSecondary,
                fontFamily = CairoFontFamily,
                fontSize = 13.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(15.dp))
                    Text("${snapshot.humidityPercent}%", fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Air, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(15.dp))
                    Text("${snapshot.windSpeedKmh.toInt()} كم/س", fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextPrimary)
                }
            }
            Button(
                onClick = onOpenMap,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_weather_open_map_button")
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.open_on_map),
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
