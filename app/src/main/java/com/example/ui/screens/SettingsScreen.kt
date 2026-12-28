package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.app.getCurrentDebugAppCheckToken
import com.example.data.local.PreferencesStore
import com.example.data.model.UserSession
import com.example.ui.components.WeChaGlowingLogo
import com.example.ui.components.WeChaWordmark
import com.example.ui.theme.BorderGray
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WeChaOrange
import com.example.ui.theme.WeChaOrangeSoft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    session: UserSession,
    imagesUsedToday: Int,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenWeather: () -> Unit,
    onClearGuestHistory: () -> Unit,
    onCopyText: (String) -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val debugAppCheckToken = remember { getCurrentDebugAppCheckToken(context) }
    val remaining = (PreferencesStore.DAILY_IMAGE_LIMIT - imagesUsedToday).coerceAtLeast(0)
    val progress = (imagesUsedToday.toFloat() / PreferencesStore.DAILY_IMAGE_LIMIT).coerceIn(0f, 1f)

    Scaffold(
        containerColor = PureWhite,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite),
                title = {
                    Text(
                        text = stringResource(R.string.settings),
                        fontFamily = CairoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = TextPrimary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Account card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (session is UserSession.SignedIn) WeChaOrangeSoft else SoftSurface,
                    border = BorderStroke(1.dp, BorderGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (session) {
                            is UserSession.Guest -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(CircleShape).background(WeChaOrangeSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(32.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stringResource(R.string.guest_mode), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                        Text("تُحفظ محادثاتك محلياً على هذا الجهاز", fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextSecondary)
                                    }
                                }
                                Button(
                                    onClick = onOpenSignIn,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_google_sign_in_button")
                                ) {
                                    Text(stringResource(R.string.google_sign_in_title), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }

                            is UserSession.SignedIn -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (!session.photoUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = session.photoUrl,
                                            contentDescription = session.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(52.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(52.dp).clip(CircleShape).background(WeChaOrange),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(session.displayName.take(1).uppercase(), color = PureWhite, fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(session.displayName, fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                                        Text(session.email, fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextSecondary)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.CloudDone, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(14.dp))
                                            Text(stringResource(R.string.cloud_synced), fontFamily = CairoFontFamily, fontSize = 11.sp, color = SuccessGreen)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, BorderGray),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.sign_out), color = TextPrimary, fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Daily image quota card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Image, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(22.dp))
                                Text(stringResource(R.string.image_quota_title), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                            }
                            Text(
                                text = "المتبقي: $remaining / ${PreferencesStore.DAILY_IMAGE_LIMIT}",
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = WeChaOrange,
                                fontSize = 13.sp
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = WeChaOrange,
                            trackColor = WeChaOrangeSoft,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                        )
                        Text(
                            text = "المحادثة النصية مجانية ومفتوحة، وتصميم/تعديل الصور حتى 5 صور يومياً (يتجدد كل يوم).",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                // Notifications switch
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.notifications_title), fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
                            Text(stringResource(R.string.notifications_desc), fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextSecondary)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = WeChaOrange),
                            modifier = Modifier.testTag("settings_notifications_switch")
                        )
                    }
                }

                // Live weather shortcut
                Surface(
                    onClick = onOpenWeather,
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderGray),
                    modifier = Modifier.fillMaxWidth().testTag("settings_weather_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = WeChaOrange, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.live_weather), fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextPrimary)
                            Text("عرض حالة الطقس الحالية لموقعك الجغرافي الحقيقي", fontFamily = CairoFontFamily, fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                }

                // Clear local guest history
                Surface(
                    onClick = onClearGuestHistory,
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderGray),
                    modifier = Modifier.fillMaxWidth().testTag("settings_clear_guest_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(24.dp))
                        Text(
                            text = stringResource(R.string.clear_guest_history),
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                    }
                }

                // Debug-only App Check token helper for sideloaded Debug APKs
                if (debugAppCheckToken != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = WeChaOrangeSoft,
                        border = BorderStroke(1.dp, WeChaOrange.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "رمز Debug App Check (نسخة الاختبار)",
                                fontFamily = CairoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "إذا كنت تختبر نسخة Debug APK على الهاتف، انسخ هذا الرمز وأضفه في Firebase Console ← App Check ← Manage debug tokens.",
                                fontFamily = CairoFontFamily,
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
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
                                    .testTag("settings_copy_debug_token_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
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
                }

                // About WE CHA AI footer
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SoftSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WeChaGlowingLogo(size = 48.dp, animateGlow = false)
                        WeChaWordmark(fontSize = 18.sp)
                        Text(
                            text = "مساعدك الذكي العربي المستقل",
                            fontFamily = CairoFontFamily,
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
