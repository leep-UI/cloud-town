package com.example.cloudtown.p62c0a1b.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudtown.p62c0a1b.state.AudioTrack
import com.example.cloudtown.p62c0a1b.state.CloudTownUiState
import com.example.cloudtown.p62c0a1b.state.FocusPreset
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

/**
 * 左侧悬浮窗：「气象与氛围控制台」
 * - 5 种天气控制（与主舞台点云双向同步）
 * - 总环境音开关 + 4 轨独立音量（雨声、风声、虫鸣、轻音）
 * - 专注/放松计时器入口（1分演示、15分、25分、45分）
 */
@Composable
fun WeatherControlWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onSelectWeather: (WeatherType) -> Unit,
    onToggleAmbience: (Boolean) -> Unit,
    onCycleTrackVolume: (AudioTrack) -> Unit,
    onSelectFocusPreset: (FocusPreset) -> Unit,
    onToggleFocusTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CloudTownGlassPanel(
        palette = palette,
        modifier = modifier
            .width(214.dp)
            .height(418.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 标题栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "气象与氛围",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    style = PicoTheme.typography.titleMedium,
                    color = palette.titleColor,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.badgeBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = uiState.currentWeather.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                        color = palette.badgeText,
                    )
                }
            }

            // 五天气切换按钮
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WeatherType.entries.forEach { weather ->
                    val isSelected = uiState.currentWeather == weather
                    val containerColor = if (isSelected) palette.cardActiveSurface else palette.cardSurface
                    val contentColor = if (isSelected) palette.accentContentColor else palette.titleColor

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(containerColor)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) palette.accentColor else palette.borderColor.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                            )
                            .spatialHoverEffect()
                            .clickable { onSelectWeather(weather) }
                            .semantics { contentDescription = "切换天气_${weather.displayName}" }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WeatherGlyphIcon(
                            weather = weather,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = weather.displayName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.titleSmall,
                            color = contentColor,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Text(
                                text = "当前",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelMedium,
                                color = contentColor,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderColor.copy(alpha = 0.5f))

            // 四轨独立环境混音
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.isAmbienceEnabled) "环境音" else "已静音",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.bodyMedium,
                        color = palette.titleColor,
                    )
                    Switch(
                        checked = uiState.isAmbienceEnabled,
                        onCheckedChange = onToggleAmbience,
                        modifier = Modifier.semantics { contentDescription = "环境音开关" },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AudioTrack.entries.forEach { track ->
                        val vol = uiState.audioVolumes.volumeOf(track)
                        val active = uiState.isAmbienceEnabled && vol > 0.05f
                        val pct = (vol * 100f).toInt()
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.cardSurface else palette.cardSurface.copy(alpha = 0.45f))
                                .border(
                                    width = 1.dp,
                                    color = if (active) palette.accentColor.copy(alpha = 0.75f) else palette.borderColor.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .spatialHoverEffect()
                                .clickable { onCycleTrackVolume(track) }
                                .semantics { contentDescription = "音轨_${track.displayName}" }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = track.displayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelSmall,
                                color = if (active) palette.titleColor else palette.mutedColor,
                            )
                            Text(
                                text = if (pct == 0) "关" else "${pct}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = PicoTheme.typography.bodySmall,
                                color = if (active) palette.accentColor else palette.mutedColor,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderColor.copy(alpha = 0.5f))

            // 专注放松计时（日落进度 + 结束放小光灯 + 寄明信片）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FocusPreset.entries.forEach { preset ->
                        val selected = uiState.focusPreset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) palette.cardActiveSurface else palette.cardSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.accentColor else palette.borderColor.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(7.dp),
                                )
                                .clickable { onSelectFocusPreset(preset) }
                                .semantics { contentDescription = "专注_${preset.label}" }
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = preset.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelSmall,
                                color = if (selected) palette.accentContentColor else palette.bodyColor,
                            )
                        }
                    }
                }

                val mm = uiState.focusRemainingSeconds / 60
                val ss = uiState.focusRemainingSeconds % 60
                val timeStr = String.format("%02d:%02d", mm, ss)
                Button(
                    onClick = onToggleFocusTimer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .semantics { contentDescription = "专注计时开关" },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.focusRunning) palette.cardActiveSurface else palette.cardSurface,
                        contentColor = if (uiState.focusRunning) palette.accentContentColor else palette.titleColor,
                    ),
                ) {
                    Text(
                        text = if (uiState.focusRunning) "专注 $timeStr · 暂停" else "开始专注 $timeStr",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
