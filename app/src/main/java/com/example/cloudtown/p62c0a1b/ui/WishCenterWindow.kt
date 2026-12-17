package com.example.cloudtown.p62c0a1b.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudtown.p62c0a1b.state.CloudTownUiState
import com.example.cloudtown.p62c0a1b.state.TownWish
import com.pico.spatial.ui.design.LinearProgressDefaults
import com.pico.spatial.ui.design.LinearProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.delay

/**
 * 中央悬浮窗：「因果观测台」
 * - 标题《云朵小镇》、心愿进度 0/5..5/5 与左右窗真实开关
 * - 简洁时间流因果卡片：逐格点亮当前天象引发的连锁反应
 * - 居民微观互动与反馈播报
 */
@Composable
fun WishCenterWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onToggleWeatherWindow: (Boolean) -> Unit,
    onToggleAtlasWindow: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalWishes = TownWish.entries.size
    val activeWish = uiState.currentWish

    var revealedSteps by remember { mutableIntStateOf(4) }
    LaunchedEffect(
        uiState.currentWeather,
        uiState.wishCompleteTick,
        uiState.focusCompleteTick,
        uiState.causalHeadline,
    ) {
        revealedSteps = 1
        for (step in 2..4) {
            delay(260L)
            revealedSteps = step
        }
    }

    CloudTownGlassPanel(
        palette = palette,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部：标题 + 心愿进度 + 彩虹/专注徽章 + 左右窗开关
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "《云朵小镇》",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleLarge,
                        color = palette.titleColor,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.badgeBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (uiState.isCelebration) "庆典 · 5/5" else "${uiState.completedWishCount}/$totalWishes",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelLarge,
                            color = palette.badgeText,
                        )
                    }
                    if (uiState.showPostRainRainbow) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardActiveSurface)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "彩虹",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelMedium,
                                color = palette.accentContentColor,
                            )
                        }
                    }
                    if (uiState.focusRunning) {
                        val mm = uiState.focusRemainingSeconds / 60
                        val ss = uiState.focusRemainingSeconds % 60
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardActiveSurface)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = String.format("%02d:%02d", mm, ss),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelMedium,
                                color = palette.accentContentColor,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WindowToggleControl(
                        label = "控制台",
                        semanticLabel = "天气窗开关",
                        checked = uiState.showWeatherWindow,
                        palette = palette,
                        onCheckedChange = onToggleWeatherWindow,
                    )
                    WindowToggleControl(
                        label = "手账",
                        semanticLabel = "图鉴窗开关",
                        checked = uiState.showAtlasWindow,
                        palette = palette,
                        onCheckedChange = onToggleAtlasWindow,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (uiState.completedWishCount.toFloat() / totalWishes.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                colors = LinearProgressDefaults.linearProgressColors(
                    indicatorColor = palette.accentColor,
                    backgroundColor = palette.progressTrack,
                ),
            )

            // 当前心愿精简条（无冗长小字）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.isCelebration || activeWish == null) {
                    Text(
                        text = "小镇庆典 · 居民围圈共舞中",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleSmall,
                        color = palette.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "${activeWish.stepNumber}/$totalWishes ${activeWish.title}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleSmall,
                        color = palette.titleColor,
                        maxLines = 1,
                    )
                    Text(
                        text = activeWish.hint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = PicoTheme.typography.bodyMedium,
                        color = palette.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 紧凑单行因果观测流
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardSurface)
                    .border(1.5.dp, palette.borderColor.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.causalSteps.forEachIndexed { idx, stepLabel ->
                    val lit = idx < revealedSteps
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (lit) palette.cardActiveSurface else palette.progressTrack)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stepLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelMedium,
                            color = if (lit) palette.accentContentColor else palette.mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (idx < uiState.causalSteps.lastIndex) {
                        Text(
                            text = "→",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx + 1 < revealedSteps) palette.accentColor else palette.mutedColor,
                        )
                    }
                }
            }

            // 简短状态播报
            val bottomLine = if (
                uiState.feedbackMessage.startsWith("轻触") ||
                uiState.feedbackMessage.startsWith("拨动")
            ) {
                uiState.residentNote
            } else {
                uiState.feedbackMessage
            }
            Text(
                text = bottomLine,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                style = PicoTheme.typography.bodyMedium,
                color = palette.bodyColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WindowToggleControl(
    label: String,
    semanticLabel: String,
    checked: Boolean,
    palette: CloudTownPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = PicoTheme.typography.bodyMedium,
            color = palette.bodyColor,
            maxLines = 1,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = semanticLabel },
        )
    }
}
