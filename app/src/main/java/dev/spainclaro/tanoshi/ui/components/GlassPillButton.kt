package dev.spainclaro.tanoshi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class GlassPillVariant {
    /** Vibrant violet / purple primary action. */
    Primary,

    /** Cyan / teal secondary action. */
    Secondary,
}

data class GlassPillColors(
    val top: Color,
    val bottom: Color,
    val glow: Color,
)

private val PrimaryPillColors = GlassPillColors(
    top = Color(0xFFA78BFA),
    bottom = Color(0xFF7C3AED),
    glow = Color(0xFF8B5CF6),
)

private val SecondaryPillColors = GlassPillColors(
    top = Color(0xFF67E8F9),
    bottom = Color(0xFF14B8A6),
    glow = Color(0xFF22D3EE),
)

/**
 * Frosted translucent glass pill.
 *
 * Layered gradients + a specular border + a coloured outer glow give the 3D
 * glass look without any runtime backdrop blur, so it stays cheap on mid-range
 * devices. Pressed/hovered states use a small scale + brightness shift.
 *
 * @param text centred label
 * @param onClick click action
 * @param modifier layout modifier; width is driven by the caller (e.g. weight)
 * @param variant primary violet or secondary cyan palette
 * @param colors optional custom palette, overriding [variant]
 * @param enabled disables interaction and dims the pill
 * @param icon optional leading icon
 * @param loading shows a spinner instead of the icon
 */
@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: GlassPillVariant = GlassPillVariant.Primary,
    colors: GlassPillColors? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
    pillHeight: Dp = 60.dp,
    reflectionHeight: Dp = 12.dp,
    showReflection: Boolean = true,
) {
    val palette = colors ?: when (variant) {
        GlassPillVariant.Primary -> PrimaryPillColors
        GlassPillVariant.Secondary -> SecondaryPillColors
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            pressed -> 0.96f
            hovered -> 1.02f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "glassPillScale",
    )
    val highlight by animateColorAsState(
        targetValue = when {
            pressed -> Color.White.copy(alpha = 0.20f)
            hovered -> Color.White.copy(alpha = 0.10f)
            else -> Color.White.copy(alpha = 0f)
        },
        label = "glassPillHighlight",
    )
    val alpha = if (enabled) 1f else 0.48f

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeight)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = palette.glow.copy(alpha = 0.35f),
                    spotColor = palette.glow.copy(alpha = 0.50f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.32f),
                            palette.top.copy(alpha = 0.82f),
                            palette.bottom.copy(alpha = 0.88f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.88f),
                            Color.White.copy(alpha = 0.22f),
                        ),
                    ),
                    shape = CircleShape,
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(highlight),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else if (icon != null) {
                    androidx.compose.material3.Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                }
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (showReflection) {
            // Cheap 2D "surface reflection": a mirrored pill silhouette that
            // fades out downward. No blur, no shader, no extra composition.
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(reflectionHeight)
                    .graphicsLayer {
                        scaleX = 0.94f
                        this.alpha = if (enabled) 1f else 0.5f
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.bottom.copy(alpha = 0.30f),
                                palette.top.copy(alpha = 0.12f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
    }
}
