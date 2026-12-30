package com.reelsban.app.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelsban.app.blocker.AccessibilityServiceStatus
import com.reelsban.app.blocker.DeviceCompatibility
import com.reelsban.app.blocker.OemPowerGuide
import com.reelsban.app.data.StatsLogic
import com.reelsban.app.model.BlockActionMode
import com.reelsban.app.model.BlockEventRecord
import com.reelsban.app.model.BlockedPlatform
import com.reelsban.app.model.DailyBlockStat
import com.reelsban.app.ui.theme.EmeraldPrimary
import com.reelsban.app.ui.theme.InstagramViolet
import com.reelsban.app.ui.theme.WarningAmber
import com.reelsban.app.ui.theme.YouTubeRose
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onToggleYouTube: (Boolean) -> Unit,
    onToggleInstagram: (Boolean) -> Unit,
    onToggleBrowserBypass: (Boolean) -> Unit,
    onToggleYouTubeDailyLimit: (Boolean) -> Unit = {},
    onSelectYouTubeDailyLimitMinutes: (Int) -> Unit = {},
    onResetTodayYouTubeUsage: () -> Unit = {},
    onSelectActionMode: (BlockActionMode) -> Unit,
    onToggleToastFeedback: (Boolean) -> Unit,
    onSelectMinutesSaved: (Int) -> Unit,
    onResetStats: () -> Unit,
) {
    var showAndroid13GuideDialog by remember { mutableStateOf(false) }
    var showPowerGuideDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    val powerGuide = remember {
        DeviceCompatibility.getOemPowerGuide(Build.MANUFACTURER, Build.BRAND)
    }

    val statusText = when {
        uiState.serviceStatus == AccessibilityServiceStatus.DISABLED -> "접근성 권한 필요"
        uiState.serviceStatus == AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED -> "서비스 재시작 필요"
        uiState.settings.isMasterEnabled -> "실시간 보호 중"
        else -> "일시 정지됨"
    }
    val statusColor = when {
        uiState.serviceStatus == AccessibilityServiceStatus.DISABLED -> WarningAmber
        uiState.serviceStatus == AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED -> YouTubeRose
        uiState.settings.isMasterEnabled -> EmeraldPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "릴스금지",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = statusColor,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ServiceStatusCard(
                    serviceStatus = uiState.serviceStatus,
                    isMasterEnabled = uiState.settings.isMasterEnabled,
                    onToggleMaster = onToggleMaster,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppDetailsSettings = onOpenAppDetailsSettings,
                    onShowGuide = { showAndroid13GuideDialog = true },
                )
            }

            item {
                HeroStatsCard(
                    uiState = uiState,
                )
            }

            item {
                PlatformTogglesCard(
                    uiState = uiState,
                    onToggleYouTube = onToggleYouTube,
                    onToggleInstagram = onToggleInstagram,
                    onToggleBrowserBypass = onToggleBrowserBypass,
                )
            }

            item {
                YouTubeTimeLimitCard(
                    enabled = uiState.settings.youtubeDailyLimitEnabled,
                    limitMinutes = uiState.settings.youtubeDailyLimitMinutes,
                    usedSeconds = uiState.todayYouTubeUsedSeconds,
                    onToggleEnabled = onToggleYouTubeDailyLimit,
                    onSelectMinutes = onSelectYouTubeDailyLimitMinutes,
                    onResetUsage = onResetTodayYouTubeUsage,
                )
            }

            item {
                WeeklyChartCard(
                    last7Days = uiState.stats.last7Days,
                )
            }

            item {
                SettingsCard(
                    uiState = uiState,
                    powerGuide = powerGuide,
                    onSelectActionMode = onSelectActionMode,
                    onToggleToastFeedback = onToggleToastFeedback,
                    onSelectMinutesSaved = onSelectMinutesSaved,
                    onOpenPowerGuide = { showPowerGuideDialog = true },
                    onClickResetStats = { showResetConfirmDialog = true },
                )
            }

            item {
                RecentEventsCard(
                    events = uiState.stats.recentEvents.take(10),
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }

    if (showAndroid13GuideDialog) {
        AlertDialog(
            onDismissRequest = { showAndroid13GuideDialog = false },
            title = {
                Text(
                    text = "Android 13 이상 접근성 허용 방법",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "APK를 직접 설치한 경우 보안 정책 때문에 접근성 스위치가 회색으로 잠겨 있을 수 있습니다.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("1. 아래 [앱 정보 열기]를 누릅니다.", fontSize = 14.sp)
                    Text("2. 화면 우측 상단 ⋮ 메뉴를 누릅니다.", fontSize = 14.sp)
                    Text("3. [제한된 설정 허용]을 선택합니다.", fontSize = 14.sp)
                    Text("4. 접근성 설정으로 돌아가 [릴스금지]를 켭니다.", fontSize = 14.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAndroid13GuideDialog = false
                        onOpenAppDetailsSettings()
                    },
                ) {
                    Text("앱 정보 열기")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAndroid13GuideDialog = false }) {
                    Text("닫기")
                }
            },
        )
    }

    if (showPowerGuideDialog) {
        AlertDialog(
            onDismissRequest = { showPowerGuideDialog = false },
            title = {
                Text(
                    text = powerGuide.title,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    powerGuide.steps.forEachIndexed { index, step ->
                        Text("${index + 1}. $step", fontSize = 14.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPowerGuideDialog = false
                        onOpenBatteryOptimizationSettings()
                    },
                ) {
                    Text("설정 열기")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPowerGuideDialog = false }) {
                    Text("닫기")
                }
            },
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = {
                Text("통계를 초기화할까요?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("누적 차단 횟수, 7일 기록, 최근 차단 내역이 삭제됩니다. 차단 설정은 그대로 유지됩니다.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onResetStats()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("초기화")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("취소")
                }
            },
        )
    }
}

@Composable
private fun ServiceStatusCard(
    serviceStatus: AccessibilityServiceStatus,
    isMasterEnabled: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onShowGuide: () -> Unit,
) {
    when (serviceStatus) {
        AccessibilityServiceStatus.DISABLED -> {
            val isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = WarningAmber.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = "접근성 서비스 권한이 필요합니다",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = if (isAndroid13Plus) {
                                    "APK 직접 설치 시 ① 제한된 설정 허용 → ② 접근성 켜기 순서로 진행하세요."
                                } else {
                                    "쇼츠와 릴스 화면 진입만 감지하기 위해 사용됩니다."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                    if (isAndroid13Plus) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = onOpenAppDetailsSettings,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "1. 제한된 설정",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarningAmber,
                                    contentColor = Color(0xFF1F1300),
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "2. 접근성 켜기",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        TextButton(
                            onClick = onShowGuide,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        ) {
                            Text("자세한 설치 방법", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarningAmber,
                                    contentColor = Color(0xFF1F1300),
                                ),
                            ) {
                                Text("접근성 설정 열기", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = onShowGuide) {
                                Text("Android 13+ 방법", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        AccessibilityServiceStatus.CRASHED_OR_DISCONNECTED -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = YouTubeRose.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, YouTubeRose.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = YouTubeRose,
                            modifier = Modifier.size(26.dp),
                        )
                        Column {
                            Text(
                                text = "접근성 서비스가 중지되었습니다",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = "시스템 종료·업데이트·메모리 정리로 차단 서비스가 끊어졌습니다. 접근성 설정에서 [릴스금지]를 껐다가 다시 켜주세요.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = YouTubeRose,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text("접근성 설정에서 다시 켜기", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        AccessibilityServiceStatus.RUNNING -> {
            val activeColor = if (isMasterEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = if (isMasterEnabled) {
                    EmeraldPrimary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                border = BorderStroke(1.dp, activeColor.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isMasterEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = if (isMasterEnabled) "전체 차단 활성화됨" else "차단이 일시 정지됨",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = if (isMasterEnabled) {
                                    "쇼츠·릴스 진입 시 즉시 차단합니다"
                                } else {
                                    "스위치를 켜면 다시 보호를 시작합니다"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                    Switch(
                        checked = isMasterEnabled,
                        onCheckedChange = onToggleMaster,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = EmeraldPrimary,
                            checkedThumbColor = Color.White,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatsCard(uiState: DashboardUiState) {
    val stats = uiState.stats
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "오늘의 방어",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "${stats.todayTotalCount}회 방어",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "아낀 시간 약 ${StatsLogic.formatSavedDuration(stats.todaySavedMinutes)}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(EmeraldPrimary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlatformPill(
                    modifier = Modifier.weight(1f),
                    label = "YouTube 쇼츠",
                    countText = "${stats.todayYouTubeCount}회",
                    accent = YouTubeRose,
                )
                PlatformPill(
                    modifier = Modifier.weight(1f),
                    label = "Instagram 릴스",
                    countText = "${stats.todayInstagramCount}회",
                    accent = InstagramViolet,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryStatItem(label = "누적 차단", value = "${stats.totalCount}회")
                SummaryStatItem(
                    label = "총 아낀 시간",
                    value = StatsLogic.formatSavedDuration(stats.totalSavedMinutes),
                )
                SummaryStatItem(label = "연속 방어", value = "${stats.activeDaysStreak}일")
            }
        }
    }
}

@Composable
private fun PlatformPill(
    modifier: Modifier = Modifier,
    label: String,
    countText: String,
    accent: Color,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = countText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun SummaryStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun PlatformTogglesCard(
    uiState: DashboardUiState,
    onToggleYouTube: (Boolean) -> Unit,
    onToggleInstagram: (Boolean) -> Unit,
    onToggleBrowserBypass: (Boolean) -> Unit,
) {
    val stats = uiState.stats
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "차단 대상",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )

            PlatformToggleRow(
                title = "YouTube 쇼츠",
                subtitle = "오늘 ${stats.todayYouTubeCount}회 · 누적 ${stats.totalYouTubeCount}회",
                accent = YouTubeRose,
                icon = Icons.Rounded.PlayArrow,
                switchTag = "switch_youtube",
                checked = uiState.settings.blockYouTubeShorts,
                onCheckedChange = onToggleYouTube,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PlatformToggleRow(
                title = "Instagram 릴스",
                subtitle = "오늘 ${stats.todayInstagramCount}회 · 누적 ${stats.totalInstagramCount}회",
                accent = InstagramViolet,
                icon = Icons.Rounded.PlayArrow,
                switchTag = "switch_instagram",
                checked = uiState.settings.blockInstagramReels,
                onCheckedChange = onToggleInstagram,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PlatformToggleRow(
                title = "웹 브라우저 우회 차단",
                subtitle = "Chrome·삼성 인터넷 등에서 쇼츠/릴스 URL 차단",
                accent = EmeraldPrimary,
                icon = Icons.Rounded.Language,
                switchTag = "switch_browser",
                checked = uiState.settings.blockBrowserShortsAndReels,
                onCheckedChange = onToggleBrowserBypass,
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Text(
                    text = "일반 유튜브 영상, 인스타 DM·피드·스토리는 그대로 쓸 수 있고, 팝업 화면(창 열기)·분할 화면·모바일 브라우저 우회도 함께 차단합니다.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PlatformToggleRow(
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    switchTag: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            modifier = Modifier.testTag(switchTag),
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = accent,
                checkedThumbColor = Color.White,
            ),
        )
    }
}

@Composable
private fun YouTubeTimeLimitCard(
    enabled: Boolean,
    limitMinutes: Int,
    usedSeconds: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onResetUsage: () -> Unit,
) {
    val safeLimit = limitMinutes.coerceIn(5, 480)
    val usedMinutes = usedSeconds / 60
    val ratio = (usedSeconds.toFloat() / (safeLimit * 60f)).coerceIn(0f, 1f)
    val progressColor = when {
        ratio >= 1f -> YouTubeRose
        ratio >= 0.8f -> WarningAmber
        else -> EmeraldPrimary
    }
    val presets = listOf(15, 30, 60, 90, 120)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(progressColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = progressColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "YouTube 일일 시청시간 제한",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "오늘 ${usedMinutes}분 / ${safeLimit}분 사용 (자정 초기화)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    modifier = Modifier.testTag("switch_youtube_limit"),
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = YouTubeRose,
                        checkedThumbColor = Color.White,
                    ),
                )
            }

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { preset ->
                    val selected = safeLimit == preset
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectMinutes(preset) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            EmeraldPrimary.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) EmeraldPrimary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${preset}분",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSelectMinutes((safeLimit - 5).coerceAtLeast(5)) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("-5분", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onSelectMinutes((safeLimit + 5).coerceAtMost(480)) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("+5분", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (usedSeconds > 0) {
                    TextButton(
                        onClick = onResetUsage,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("오늘 시청시간 초기화", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyChartCard(last7Days: List<DailyBlockStat>) {
    val maxTotal = (last7Days.maxOfOrNull { it.totalCount } ?: 0).coerceAtLeast(1)
    val todayIso = last7Days.lastOrNull()?.dateIso.orEmpty()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "최근 7일 차단 추이",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(label = "쇼츠", color = YouTubeRose)
                    LegendDot(label = "릴스", color = InstagramViolet)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom,
            ) {
                last7Days.forEach { day ->
                    val isToday = day.dateIso == todayIso
                    val totalRatio = day.totalCount.toFloat() / maxTotal.toFloat()
                    val ytRatio = if (day.totalCount > 0) {
                        day.youtubeCount.toFloat() / day.totalCount.toFloat()
                    } else {
                        0f
                    }
                    val igRatio = if (day.totalCount > 0) {
                        day.instagramCount.toFloat() / day.totalCount.toFloat()
                    } else {
                        0f
                    }
                    val barAreaHeight = 96.dp
                    val totalBarHeight = if (day.totalCount == 0) {
                        6.dp
                    } else {
                        (barAreaHeight * totalRatio).coerceAtLeast(12.dp)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (day.totalCount > 0) "${day.totalCount}" else "",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isToday) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.height(16.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(barAreaHeight),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (day.totalCount == 0) {
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(totalBarHeight)
                                        .clip(RoundedCornerShape(6.dp)),
                                ) {
                                    if (day.instagramCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(igRatio)
                                                .background(InstagramViolet),
                                        )
                                    }
                                    if (day.youtubeCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(ytRatio)
                                                .background(YouTubeRose),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = koreanDayLabel(day.dateIso),
                            fontSize = 12.sp,
                            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isToday) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsCard(
    uiState: DashboardUiState,
    powerGuide: OemPowerGuide,
    onSelectActionMode: (BlockActionMode) -> Unit,
    onToggleToastFeedback: (Boolean) -> Unit,
    onSelectMinutesSaved: (Int) -> Unit,
    onOpenPowerGuide: () -> Unit,
    onClickResetStats: () -> Unit,
) {
    val settings = uiState.settings
    val savedMinuteOptions = listOf(5, 10, 15, 20)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "차단 동작 및 설정",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BlockActionMode.entries.forEach { mode ->
                    val selected = settings.actionMode == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("action_mode_${mode.name}")
                            .clickable { onSelectActionMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            EmeraldPrimary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) EmeraldPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) {
                                    Icons.Rounded.RadioButtonChecked
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = mode.label,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    text = mode.description,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "차단 시 알림 토스트 표시",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "방어할 때마다 오늘 몇 번째 차단인지 짧게 알려줍니다.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = settings.showToastFeedback,
                    onCheckedChange = onToggleToastFeedback,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = EmeraldPrimary,
                        checkedThumbColor = Color.White,
                    ),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "1회 차단당 아낀 시간 기준",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedMinuteOptions.forEach { minutes ->
                        val selected = settings.minutesSavedPerBlock == minutes
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectMinutesSaved(minutes) },
                            label = { Text("${minutes}분") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldPrimary,
                            ),
                        )
                    }
                }
            }

            if (!uiState.isBatteryOptimizationIgnored) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenPowerGuide() }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = WarningAmber,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = powerGuide.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = powerGuide.steps.firstOrNull().orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedButton(
                onClick = onClickResetStats,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("button_reset_stats"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("통계 초기화")
            }
        }
    }
}

@Composable
private fun RecentEventsCard(events: List<BlockEventRecord>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "최근 차단 기록",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }

            if (events.isEmpty()) {
                Text(
                    text = "아직 차단 기록이 없습니다. 쇼츠나 릴스에 들어가면 자동으로 여기에 쌓여요.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                events.forEachIndexed { index, event ->
                    val accent = when (event.platform) {
                        BlockedPlatform.YOUTUBE_SHORTS -> YouTubeRose
                        BlockedPlatform.INSTAGRAM_REELS -> InstagramViolet
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = "${event.platform.displayName} ${event.platform.featureName}",
                                        color = accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = formatTimestamp(event.timestampMillis),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = event.reason,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (index < events.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

private fun koreanDayLabel(dateIso: String): String {
    val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return "?"
    return when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }
}

private val eventTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")

private fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(eventTimeFormatter)
