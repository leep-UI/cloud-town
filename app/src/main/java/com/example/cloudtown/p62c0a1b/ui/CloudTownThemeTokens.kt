package com.example.cloudtown.p62c0a1b.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cloudtown.p62c0a1b.state.DayPhase
import com.example.cloudtown.p62c0a1b.state.WeatherType
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CloudTownPalette(
    val panelWash: Color,
    val cardSurface: Color,
    val cardActiveSurface: Color,
    val borderColor: Color,
    val accentColor: Color,
    val accentContentColor: Color,
    val titleColor: Color,
    val bodyColor: Color,
    val mutedColor: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val progressTrack: Color,
)

@Composable
fun rememberCloudTownPalette(
    weather: WeatherType,
    dayPhase: DayPhase = DayPhase.NOON,
    isCelebration: Boolean = false,
): CloudTownPalette {
    return remember(weather, dayPhase, isCelebration) {
        when {
            weather == WeatherType.NIGHT || dayPhase == DayPhase.NIGHT -> CloudTownPalette(
                panelWash = Color(0xE2162038),
                cardSurface = Color(0xD6223154),
                cardActiveSurface = Color(0xFFFBBF24),
                borderColor = Color(0xFF708CD4),
                accentColor = Color(0xFFFCD34D),
                accentContentColor = Color(0xFF1E1A0E),
                titleColor = Color(0xFFFFFFFF),
                bodyColor = Color(0xFFE2E8F0),
                mutedColor = Color(0xFFB4C3D8),
                badgeBg = Color(0xFF314266),
                badgeText = Color(0xFFFDE68A),
                progressTrack = Color(0x48FBBF24),
            )

            weather == WeatherType.RAIN -> CloudTownPalette(
                panelWash = Color(0xE6EFF6FE),
                cardSurface = Color(0xD8E0EEFC),
                cardActiveSurface = Color(0xFF2B6EE8),
                borderColor = Color(0xFF7BB7FA),
                accentColor = Color(0xFF1D4ED8),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF101D33),
                bodyColor = Color(0xFF243957),
                mutedColor = Color(0xFF475C7D),
                badgeBg = Color(0xFFD6E8FF),
                badgeText = Color(0xFF1E3A8A),
                progressTrack = Color(0x382563EB),
            )

            weather == WeatherType.SNOW -> CloudTownPalette(
                panelWash = Color(0xE8F6FAFF),
                cardSurface = Color(0xDAE6F1FC),
                cardActiveSurface = Color(0xFF0284C7),
                borderColor = Color(0xFF8DD4FA),
                accentColor = Color(0xFF0369A1),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF0F2033),
                bodyColor = Color(0xFF243D57),
                mutedColor = Color(0xFF4A637D),
                badgeBg = Color(0xFFD8F0FE),
                badgeText = Color(0xFF075985),
                progressTrack = Color(0x380284C7),
            )

            weather == WeatherType.WIND -> CloudTownPalette(
                panelWash = Color(0xE6EFFBF6),
                cardSurface = Color(0xD8DCF6EB),
                cardActiveSurface = Color(0xFF0D9D6E),
                borderColor = Color(0xFF6FE0A8),
                accentColor = Color(0xFF047857),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF0D261D),
                bodyColor = Color(0xFF1E4437),
                mutedColor = Color(0xFF3E6859),
                badgeBg = Color(0xFFC8F7E3),
                badgeText = Color(0xFF064E3B),
                progressTrack = Color(0x38059669),
            )

            dayPhase == DayPhase.DAWN -> CloudTownPalette(
                panelWash = Color(0xE6FDF3F9), // 晨曦粉紫柔光
                cardSurface = Color(0xD8FBEAF4),
                cardActiveSurface = Color(0xFFC85A9E),
                borderColor = if (isCelebration) Color(0xFFF59E0B) else Color(0xFFE4A9CF),
                accentColor = Color(0xFF9D2E76),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF2D1426),
                bodyColor = Color(0xFF4B2840),
                mutedColor = Color(0xFF724D66),
                badgeBg = Color(0xFFFCE2F2),
                badgeText = Color(0xFF831843),
                progressTrack = Color(0x38BE185D),
            )

            dayPhase == DayPhase.DUSK -> CloudTownPalette(
                panelWash = Color(0xE6FFF6EA), // 黄昏琥珀
                cardSurface = Color(0xD8FEEBD2),
                cardActiveSurface = Color(0xFFE07A18),
                borderColor = Color(0xFFF5B257),
                accentColor = Color(0xFFB45309),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF29180B),
                bodyColor = Color(0xFF492F1A),
                mutedColor = Color(0xFF735035),
                badgeBg = Color(0xFFFDE3B4),
                badgeText = Color(0xFF78350F),
                progressTrack = Color(0x38D97706),
            )

            else -> CloudTownPalette(
                panelWash = Color(0xE6FFFDF6), // 正午暖白
                cardSurface = Color(0xD8FFF5E0),
                cardActiveSurface = Color(0xFFE5951E),
                borderColor = if (isCelebration) Color(0xFFF59E0B) else Color(0xFFDAB97E),
                accentColor = Color(0xFFC26404),
                accentContentColor = Color(0xFFFFFFFF),
                titleColor = Color(0xFF211A10),
                bodyColor = Color(0xFF3A3022),
                mutedColor = Color(0xFF5D503E),
                badgeBg = Color(0xFFFEEDB8),
                badgeText = Color(0xFF7C3509),
                progressTrack = Color(0x38D97706),
            )
        }
    }
}

/**
 * 悬浮玻璃窗口外壳：开启原生 Material.Regular 玻璃层与四段色温柔和色调，支持高光暖框提示。
 */
@Composable
fun CloudTownGlassPanel(
    palette: CloudTownPalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val strokeColor = if (highlighted) palette.accentColor else palette.borderColor
    val strokeWidth = if (highlighted) 2.5.dp else 1.5.dp
    Box(
        modifier = modifier
            .clip(shape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .background(palette.panelWash)
            .border(width = strokeWidth, color = strokeColor, shape = shape),
    ) {
        content()
    }
}

@Composable
fun WeatherGlyphIcon(
    weather: WeatherType,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.24f
        val stroke = (minOf(w, h) * 0.09f).coerceAtLeast(1.8f)

        when (weather) {
            WeatherType.SUNNY -> {
                drawCircle(color = tint, radius = r, center = Offset(cx, cy))
                val rayIn = r * 1.45f
                val rayOut = r * 1.95f
                for (i in 0 until 8) {
                    val ang = (i * 45.0) * PI / 180.0
                    drawLine(
                        color = tint,
                        start = Offset(cx + (rayIn * cos(ang)).toFloat(), cy + (rayIn * sin(ang)).toFloat()),
                        end = Offset(cx + (rayOut * cos(ang)).toFloat(), cy + (rayOut * sin(ang)).toFloat()),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }

            WeatherType.RAIN -> {
                drawCloudSilhouette(tint, cx, cy - h * 0.10f, w * 0.58f, h * 0.30f)
                for (dx in listOf(-w * 0.16f, 0f, w * 0.16f)) {
                    drawLine(
                        color = tint,
                        start = Offset(cx + dx, cy + h * 0.12f),
                        end = Offset(cx + dx - w * 0.06f, cy + h * 0.34f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }

            WeatherType.SNOW -> {
                val arm = minOf(w, h) * 0.36f
                for (i in 0 until 3) {
                    val ang = (i * 60.0) * PI / 180.0
                    val dx = (arm * cos(ang)).toFloat()
                    val dy = (arm * sin(ang)).toFloat()
                    drawLine(tint, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), strokeWidth = stroke, cap = StrokeCap.Round)
                }
                drawCircle(tint, radius = stroke * 0.9f, center = Offset(cx, cy))
            }

            WeatherType.WIND -> {
                val p1 = Path().apply {
                    moveTo(w * 0.15f, h * 0.38f)
                    lineTo(w * 0.72f, h * 0.38f)
                    cubicTo(w * 0.88f, h * 0.38f, w * 0.88f, h * 0.20f, w * 0.70f, h * 0.22f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.18f, h * 0.62f)
                    lineTo(w * 0.78f, h * 0.62f)
                    cubicTo(w * 0.90f, h * 0.62f, w * 0.90f, h * 0.80f, w * 0.74f, h * 0.78f)
                }
                drawPath(p1, tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
                drawPath(p2, tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
            }

            WeatherType.NIGHT -> {
                val moon = Path().apply {
                    moveTo(cx + r * 0.35f, cy - r * 1.25f)
                    cubicTo(
                        cx - r * 1.15f, cy - r * 1.05f,
                        cx - r * 1.15f, cy + r * 1.05f,
                        cx + r * 0.45f, cy + r * 1.25f,
                    )
                    cubicTo(
                        cx - r * 0.30f, cy + r * 0.75f,
                        cx - r * 0.30f, cy - r * 0.75f,
                        cx + r * 0.35f, cy - r * 1.25f,
                    )
                    close()
                }
                drawPath(moon, tint)
                drawCircle(tint, radius = stroke * 0.8f, center = Offset(cx + r * 0.95f, cy - r * 0.55f))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCloudSilhouette(
    color: Color,
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
) {
    drawCircle(color, radius = height * 0.52f, center = Offset(cx - width * 0.22f, cy + height * 0.12f))
    drawCircle(color, radius = height * 0.65f, center = Offset(cx, cy - height * 0.05f))
    drawCircle(color, radius = height * 0.48f, center = Offset(cx + width * 0.24f, cy + height * 0.14f))
}
