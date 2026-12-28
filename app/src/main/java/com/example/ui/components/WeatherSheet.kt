package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeatherUiState
import com.example.ui.theme.BorderGray
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WeChaOrange
import com.example.ui.theme.WeChaOrangeSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherSheet(
    state: WeatherUiState,
    onDismiss: () -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenMap: (WeatherSnapshot) -> Unit,
    onSendToChat: (WeatherSnapshot) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(26.dp))
                Text(
                    text = stringResource(R.string.live_weather),
                    color = TextPrimary,
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }

            when (state) {
                is WeatherUiState.Idle,
                is WeatherUiState.Loading -> {
                    CircularProgressIndicator(color = WeChaOrange, modifier = Modifier.size(36.dp))
                    Text(
                        text = "جارٍ تحديد موقعك وجلب النشرة الجوية الحية...",
                        color = TextSecondary,
                        fontFamily = CairoFontFamily,
                        fontSize = 14.sp
                    )
                }

                is WeatherUiState.PermissionRequired -> {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = WeChaOrange,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = stringResource(R.string.weather_permission_needed),
                        color = TextSecondary,
                        fontFamily = CairoFontFamily,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("weather_grant_permission_button")
                    ) {
                        Text(
                            text = stringResource(R.string.grant_permission),
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is WeatherUiState.Error -> {
                    Text(
                        text = state.message,
                        color = ErrorRed,
                        fontFamily = CairoFontFamily,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.refresh), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }

                is WeatherUiState.Success -> {
                    val snap = state.snapshot
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = WeChaOrangeSoft,
                        border = BorderStroke(1.dp, WeChaOrange.copy(alpha = 0.2f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(18.dp))
                                Text(snap.cityName, fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                            }
                            Text(
                                text = "${snap.temperatureC.toInt()}°م",
                                color = WeChaOrange,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 44.sp
                            )
                            Text(
                                text = snap.conditionAr,
                                color = TextPrimary,
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                WeatherMetric(Icons.Rounded.Thermostat, "الإحساس", "${snap.feelsLikeC.toInt()}°م")
                                WeatherMetric(Icons.Rounded.WaterDrop, "الرطوبة", "${snap.humidityPercent}%")
                                WeatherMetric(Icons.Rounded.Air, "الرياح", "${snap.windSpeedKmh.toInt()} كم/س")
                            }
                        }
                    }

                    Button(
                        onClick = { onOpenMap(snap) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("weather_open_map_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.open_on_map),
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BorderGray),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.refresh), color = TextPrimary, fontFamily = CairoFontFamily, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onSendToChat(snap)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WeChaOrange),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("إضافة للمحادثة", color = WeChaOrange, fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun WeatherMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, BorderGray)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(16.dp))
            Text(label, color = TextSecondary, fontFamily = CairoFontFamily, fontSize = 11.sp)
            Text(value, color = TextPrimary, fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
