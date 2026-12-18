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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudtown.p62c0a1b.state.CloudTownUiState
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownWish
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.delay

/**
 * 窗口三：「云端手账 / 愿望信箱」
 * - 五枚天气印章、五件全称装饰、专注次数记录
 * - 本地持久化「云端明信片」（回望瞬间自动轻柔展开并亮起金框，冷重启后保留）
 * - 一键重置（清空内存与本地持久化存档）与诚实演进蓝图说明
 */
@Composable
fun SeasonAtlasWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onSelectPostcard: (Int) -> Unit,
    onRestart: () -> Unit,
    onCollapse: (() -> Unit)? = null,
    onDetach: (() -> Unit)? = null,
    isDetached: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val activePostcard = uiState.currentPostcard
    var glowActive by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.atlasHighlightTick) {
        if (uiState.atlasHighlightTick > 0) {
            glowActive = true
            delay(2600L)
            glowActive = false
        }
    }

    CloudTownGlassPanel(
        palette = palette,
        highlighted = glowActive,
        modifier = modifier
            .width(282.dp)
            .height(512.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 标题 + 计数 + 独立/收起按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "云端手账",
                    fontSize = 18.sp,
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
                            text = "${uiState.unlockedStamps.size}/${TownWish.entries.size} · 专注${uiState.focusCompletedCount}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelMedium,
                            color = palette.badgeText,
                        )
                    }
                    if (onDetach != null && !isDetached) {
                        MiniWindowActionChip(
                            label = "独立",
                            semantic = "手账窗独立浮窗",
                            palette = palette,
                            onClick = onDetach,
                        )
                    }
                    if (onCollapse != null) {
                        MiniWindowActionChip(
                            label = if (isDetached) "关闭" else "收起",
                            semantic = "收起云端手账",
                            palette = palette,
                            onClick = onCollapse,
                        )
                    }
                }
            }

            // 五枚天气印章
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                TownWish.entries.forEach { wish ->
                    val unlocked = wish in uiState.unlockedStamps
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (unlocked) palette.cardSurface else palette.cardSurface.copy(alpha = 0.52f))
                            .border(
                                width = if (unlocked) 1.5.dp else 1.dp,
                                color = if (unlocked) palette.accentColor else palette.borderColor.copy(alpha = 0.40f),
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (unlocked) palette.cardActiveSurface else palette.progressTrack),
                            contentAlignment = Alignment.Center,
                        ) {
                            WeatherGlyphIcon(
                                weather = wish.requiredWeather,
                                tint = if (unlocked) palette.accentContentColor else palette.mutedColor,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = wish.stampName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.bodyMedium,
                            color = if (unlocked) palette.titleColor else palette.mutedColor,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Text(
                            text = if (unlocked) "已点亮" else "需${wish.requiredWeather.displayName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelSmall,
                            color = if (unlocked) palette.accentColor else palette.mutedColor,
                        )
                    }
                }
            }

            // 完整无省略的 5 件装饰徽章矩阵
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val allDecos = TownDecoration.entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    allDecos.take(3).forEach { deco ->
                        DecorationChip(
                            name = deco.displayName,
                            unlocked = deco in uiState.unlockedDecorations,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    allDecos.drop(3).forEach { deco ->
                        DecorationChip(
                            name = deco.displayName,
                            unlocked = deco in uiState.unlockedDecorations,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 本地持久化「云端明信片」高光纪念卡（点此可轮换查看历史保存的来信）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (activePostcard != null) palette.cardSurface else palette.cardSurface.copy(alpha = 0.55f))
                    .border(
                        width = if (activePostcard != null || glowActive) 2.dp else 1.dp,
                        color = if (activePostcard != null || glowActive) palette.accentColor else palette.borderColor.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(enabled = uiState.postcards.size > 1) {
                        val nextIdx = (uiState.selectedPostcardIndex + 1) % uiState.postcards.size
                        onSelectPostcard(nextIdx)
                    }
                    .semantics { contentDescription = "云端明信片卡片" }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activePostcard?.title ?: "愿望信箱 · 云端明信片",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                        color = if (activePostcard != null) palette.accentColor else palette.mutedColor,
                        maxLines = 1,
                    )
                    if (activePostcard != null) {
                        Text(
                            text = "${uiState.selectedPostcardIndex + 1}/${uiState.postcards.size} (${activePostcard.weatherBadge})",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelSmall,
                            color = palette.badgeText,
                        )
                    }
                }
                Text(
                    text = activePostcard?.message ?: "完成心愿、专注或温和照拂，小人会抬头挥手寄出明信片（本地保存）。",
                    fontSize = 11.5.sp,
                    lineHeight = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    style = PicoTheme.typography.bodySmall,
                    color = if (activePostcard != null) palette.bodyColor else palette.mutedColor,
                )
            }

            // 诚实标注：已实现能力 vs 未来演进蓝图
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardSurface.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "已实现：MR透视·拖拽花雨·空间声场·HMD回望·本地存档",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.bodyColor,
                )
                Text(
                    text = "未来演进：四季主题岛 · 真实天气同步 · 双人共享浮空岛",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.mutedColor,
                )
            }

            Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .semantics { contentDescription = "重新开始" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isCelebration) palette.accentColor else palette.cardSurface,
                    contentColor = if (uiState.isCelebration) palette.accentContentColor else palette.titleColor,
                ),
            ) {
                Text(
                    text = if (uiState.isCelebration) "庆典 · 一键重置存档" else "重新开始 / 清空存档",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = PicoTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun DecorationChip(
    name: String,
    unlocked: Boolean,
    palette: CloudTownPalette,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (unlocked) palette.cardActiveSurface else palette.progressTrack)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            style = PicoTheme.typography.labelSmall,
            color = if (unlocked) palette.accentContentColor else palette.mutedColor,
            maxLines = 1,
        )
    }
}
