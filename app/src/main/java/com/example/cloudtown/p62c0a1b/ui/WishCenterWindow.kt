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
 * 窗口二：「因果观测台」
 * - 实时时间流卡片逐格点亮当前天象/点击云朵与日月引发的连锁反应
 * - 显示当前居民情绪氛围标签、心愿进度与窗口联动开关
 */
@Composable
fun WishCenterWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onToggleWeatherWindow: (Boolean) -> Unit,
    onToggleAtlasWindow: (Boolean) -> Unit,
    onCollapse: (() -> Unit)? = null,
    onDetach: (() -> Unit)? = null,
    isDetached: Boolean = false,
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
            delay(240L)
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
            // 顶部：标题 + 进度 + 居民情绪氛围 + 左右窗开关 + 收起/独立按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "《云朵小镇》",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleLarge,
                        color = palette.titleColor,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.badgeBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = if (uiState.isCelebration) "庆典 · 5/5" else "${uiState.completedWishCount}/$totalWishes",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelLarge,
                            color = palette.badgeText,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.cardActiveSurface)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = uiState.residentMoodTag,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelMedium,
                            color = palette.accentContentColor,
                        )
                    }
                    if (uiState.showPostRainRainbow) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.badgeBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "彩虹",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                style = PicoTheme.typography.labelSmall,
                                color = palette.badgeText,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    if (onDetach != null && !isDetached) {
                        MiniWindowActionChip(
                            label = "独立",
                            semantic = "因果窗独立浮窗",
                            palette = palette,
                            onClick = onDetach,
                        )
                    }
                    if (onCollapse != null) {
                        MiniWindowActionChip(
                            label = if (isDetached) "关闭" else "收起",
                            semantic = "收起因果观测台",
                            palette = palette,
                            onClick = onCollapse,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (uiState.completedWishCount.toFloat() / totalWishes.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                colors = LinearProgressDefaults.linearProgressColors(
                    indicatorColor = palette.accentColor,
                    backgroundColor = palette.progressTrack,
                ),
            )

            // 当前心愿与 MR/3D 提示
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.isCelebration || activeWish == null) {
                    Text(
                        text = "小镇庆典 · 居民围圈欢舞中",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleSmall,
                        color = palette.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "${activeWish.stepNumber}/$totalWishes ${activeWish.title}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.titleSmall,
                        color = palette.titleColor,
                        maxLines = 1,
                    )
                    Text(
                        text = activeWish.hint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = PicoTheme.typography.bodyMedium,
                        color = palette.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 紧凑单行时间流因果卡片
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardSurface)
                    .border(1.5.dp, palette.borderColor.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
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
                            fontSize = 12.sp,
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx + 1 < revealedSteps) palette.accentColor else palette.mutedColor,
                        )
                    }
                }
            }

            // 简洁状态与居民播报
            val bottomLine = if (
                uiState.feedbackMessage.startsWith("轻触") ||
                uiState.feedbackMessage.startsWith("点击") ||
                uiState.feedbackMessage.startsWith("拨动")
            ) {
                uiState.residentNote
            } else {
                uiState.feedbackMessage
            }
            Text(
                text = bottomLine,
                fontSize = 13.sp,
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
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
