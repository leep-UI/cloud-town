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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloudtown.p62c0a1b.state.CloudTownUiState
import com.example.cloudtown.p62c0a1b.state.TownDecoration
import com.example.cloudtown.p62c0a1b.state.TownWish
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

/**
 * 右侧悬浮窗：「云端手账」
 * - 五枚天气印章点亮状态
 * - 五件微缩装饰完整徽章展示（全部显示全称，零省略号截断）
 * - 高光「云端明信片」卡片（情绪回望寄语，可切换浏览本轮已收明信片）
 * - 真实可用的「重新开始」按钮
 */
@Composable
fun SeasonAtlasWindow(
    uiState: CloudTownUiState,
    palette: CloudTownPalette,
    onSelectPostcard: (Int) -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePostcard = uiState.currentPostcard

    CloudTownGlassPanel(
        palette = palette,
        modifier = modifier
            .width(236.dp)
            .height(418.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 标题与印章计数
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "云端手账",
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
                        text = "${uiState.unlockedStamps.size}/${TownWish.entries.size}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                        color = palette.badgeText,
                    )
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
                                .size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (unlocked) palette.cardActiveSurface else palette.progressTrack),
                            contentAlignment = Alignment.Center,
                        ) {
                            WeatherGlyphIcon(
                                weather = wish.requiredWeather,
                                tint = if (unlocked) palette.accentContentColor else palette.mutedColor,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Text(
                            text = wish.stampName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.bodyMedium,
                            color = if (unlocked) palette.titleColor else palette.mutedColor,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        Text(
                            text = if (unlocked) "已点亮" else "需${wish.requiredWeather.displayName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelSmall,
                            color = if (unlocked) palette.accentColor else palette.mutedColor,
                        )
                    }
                }
            }

            // 完整无省略的 5 件装饰徽章矩阵（花坛 / 彩虹桥 / 风铃 / 雪人 / 星星灯）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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

            // 「云端明信片」高光纪念卡（简化小字，保留完整点击翻看与寄语）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (activePostcard != null) palette.cardSurface else palette.cardSurface.copy(alpha = 0.55f))
                    .border(
                        width = if (activePostcard != null) 2.dp else 1.dp,
                        color = if (activePostcard != null) palette.accentColor else palette.borderColor.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(enabled = uiState.postcards.size > 1) {
                        val nextIdx = (uiState.selectedPostcardIndex + 1) % uiState.postcards.size
                        onSelectPostcard(nextIdx)
                    }
                    .semantics { contentDescription = "云端明信片卡片" }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = activePostcard?.title ?: "云端明信片",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = PicoTheme.typography.labelLarge,
                        color = if (activePostcard != null) palette.accentColor else palette.mutedColor,
                        maxLines = 1,
                    )
                    if (activePostcard != null) {
                        Text(
                            text = "${uiState.selectedPostcardIndex + 1}/${uiState.postcards.size}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = PicoTheme.typography.labelSmall,
                            color = palette.badgeText,
                        )
                    }
                }
                Text(
                    text = activePostcard?.message ?: "完成心愿或专注即寄出明信片",
                    fontSize = 11.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    style = PicoTheme.typography.bodySmall,
                    color = if (activePostcard != null) palette.bodyColor else palette.mutedColor,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .semantics { contentDescription = "重新开始" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isCelebration) palette.accentColor else palette.cardSurface,
                    contentColor = if (uiState.isCelebration) palette.accentContentColor else palette.titleColor,
                ),
            ) {
                Text(
                    text = if (uiState.isCelebration) "庆典 · 重新开始" else "重新开始",
                    fontSize = 15.sp,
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
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            style = PicoTheme.typography.labelSmall,
            color = if (unlocked) palette.accentContentColor else palette.mutedColor,
            maxLines = 1,
        )
    }
}
