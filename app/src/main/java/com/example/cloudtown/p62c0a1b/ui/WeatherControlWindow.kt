package com.example.cloudtown.p62c0a1b.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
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
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect

/**
 * 窗口一：「气象与氛围控制台」
 * - 5 种天气快捷切换（与 3D 点击云朵/日月球双向实时同步）
 * - 原生 PICO SpatialUI Slider 四轨独立滑块（雨声、风声、虫鸣、轻音，默认 40%）与总静音开关
 * - 专注/放空倒计时（1分演示、15分、25分、45分）
 * - 支持收起成极小胶囊或弹出为独立可自由摆放浮窗
 */
@Composable
fun WeatherControlWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onSelectWeather: (WeatherType) -> Unit,
    onToggleAmbience: (Boolean) -> Unit,
    onSetTrackVolume: (AudioTrack, Float, Boolean) -> Unit,
    onSelectFocusPreset: (FocusPreset) -> Unit,
    onToggleFocusTimer: () -> Unit,
    onCollapse: (() -> Unit)? = null,
    onDetach: (() -> Unit)? = null,
    isDetached: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val breathAlpha = if (!uiState.hasInteractedWeather) {
        val transition = rememberInfiniteTransition(label = "WeatherBreathHalo")
        val animated by transition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.60f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "WeatherBreathAlpha",
        )
        animated
    } else {
        0f
    }

    CloudTownGlassPanel(
        palette = palette,
        modifier = modifier
            .width(290.dp)
            .height(518.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部：标题 + 时段天象 + 独立/收起按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "气象与氛围",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    style = PicoTheme.typography.titleMedium,
                    color = palette.titleColor,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.badgeBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${uiState.dayPhase.displayName}·${uiState.currentWeather.displayName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelMedium,
                            color = palette.badgeText,
                        )
                    }
                    if (onDetach != null && !isDetached) {
                        MiniWindowActionChip(
                            label = "独立",
                            semantic = "气象窗独立浮窗",
                            palette = palette,
                            onClick = onDetach,
                        )
                    }
                    if (onCollapse != null) {
                        MiniWindowActionChip(
                            label = if (isDetached) "关闭" else "收起",
                            semantic = "收起气象控制台",
                            palette = palette,
                            onClick = onCollapse,
                        )
                    }
                }
            }

            // 五天气快捷按钮（两列+首行全宽或紧凑单行图标卡，呼吸留白充足）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WeatherType.entries.forEach { weather ->
                    val isSelected = uiState.currentWeather == weather
                    val showBreathRing = isSelected && !uiState.hasInteractedWeather
                    val containerColor = if (isSelected) palette.cardActiveSurface else palette.cardSurface
                    val contentColor = if (isSelected) palette.accentContentColor else palette.titleColor

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (showBreathRing) {
                                    Modifier
                                        .border(
                                            width = 3.dp,
                                            color = palette.accentColor.copy(alpha = breathAlpha),
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .padding(2.dp)
                                } else {
                                    Modifier
                                }
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(containerColor)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) palette.accentColor else palette.borderColor.copy(alpha = 0.50f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .spatialHoverEffect()
                                .clickable { onSelectWeather(weather) }
                                .semantics { contentDescription = "切换天气_${weather.displayName}" }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WeatherGlyphIcon(
                                weather = weather,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = weather.displayName,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.titleSmall,
                                color = contentColor,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Text(
                                    text = if (weather == WeatherType.RAIN && uiState.isCloudOverFlowerbed) "局部落雨" else "同步中",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = PicoTheme.typography.labelSmall,
                                    color = contentColor,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderColor.copy(alpha = 0.45f))

            // 四轨原生 Slider 空间混音控制 + 环境音总开关
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.isAmbienceEnabled) "3D 空间声场" else "声场已静音",
                        fontSize = 14.sp,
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

                AudioTrack.entries.forEach { track ->
                    val vol = uiState.audioVolumes.volumeOf(track)
                    val pct = (vol * 100f).toInt()
                    val highlightedTrack = uiState.isAmbienceEnabled && when (track) {
                        AudioTrack.RAIN -> uiState.currentWeather == WeatherType.RAIN
                        AudioTrack.WIND -> uiState.currentWeather == WeatherType.WIND
                        AudioTrack.CRICKETS -> uiState.currentWeather == WeatherType.NIGHT
                        AudioTrack.MUSIC -> uiState.currentWeather == WeatherType.SUNNY || uiState.currentWeather == WeatherType.SNOW
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (highlightedTrack) palette.cardSurface else palette.cardSurface.copy(alpha = 0.55f))
                            .border(
                                width = if (highlightedTrack) 1.5.dp else 0.dp,
                                color = if (highlightedTrack) palette.accentColor.copy(alpha = 0.75f) else palette.borderColor.copy(alpha = 0f),
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = track.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelSmall,
                            color = if (highlightedTrack) palette.accentColor else palette.titleColor,
                            modifier = Modifier
                                .width(34.dp)
                                .clickable {
                                    val next = if (vol < 0.1f) 0.7f else 0f
                                    onSetTrackVolume(track, next, true)
                                }
                                .semantics { contentDescription = "音轨_${track.displayName}" },
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.progressTrack)
                                .padding(horizontal = 4.dp),
                        ) {
                            Slider(
                                value = vol,
                                onValueChange = { onSetTrackVolume(track, it, false) },
                                onValueChangeFinished = { onSetTrackVolume(track, vol, true) },
                                enabled = uiState.isAmbienceEnabled,
                                valueRange = 0f..1f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .semantics { contentDescription = "滑块_${track.displayName}" },
                            )
                        }
                        Text(
                            text = "${pct}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = PicoTheme.typography.labelSmall,
                            color = if (uiState.isAmbienceEnabled) palette.bodyColor else palette.mutedColor,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.borderColor.copy(alpha = 0.45f))

            // 专注放松计时器
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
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
                                .padding(vertical = 4.dp),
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
                        text = if (uiState.focusRunning) "专注中 $timeStr · 暂停" else "开始专注 $timeStr",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
internal fun MiniWindowActionChip(
    label: String,
    semantic: String,
    palette: CloudTownPalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(palette.cardSurface)
            .border(1.dp, palette.borderColor.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = semantic }
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            style = PicoTheme.typography.labelSmall,
            color = palette.bodyColor,
        )
    }
}
