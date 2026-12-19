package com.androidworkspace.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.androidworkspace.R
import com.androidworkspace.service.EngineType
import com.androidworkspace.ui.theme.LocalIsDarkTheme

/**
 * Renders the distinct brand logo for each AI engine:
 * - Antigravity ([EngineType.AGY]): Colorful arched "A" mark (light/dark adaptive asset)
 * - OpenCode ([EngineType.OPENCODE]): Geometric nested-square OpenCode brand mark
 * - Codex ([EngineType.CODEX]): OpenAI Codex geometric rosette mark
 */
@Composable
fun EngineLogo(
    engine: EngineType,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescription: String? = engine.displayName
) {
    val isDark = LocalIsDarkTheme.current
    val cornerRadius = (size * 0.27f).coerceAtLeast(4.dp)

    when (engine) {
        EngineType.AGY -> {
            val resId = if (isDark) R.drawable.ic_logo else R.drawable.ic_antigravity_a
            Image(
                painter = painterResource(id = resId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(cornerRadius))
            )
        }

        EngineType.OPENCODE -> {
            val containerBg = if (isDark) Color(0xFF1F1D1D) else Color(0xFF211E1E)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(containerBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_engine_opencode),
                    contentDescription = contentDescription,
                    tint = Color(0xFFF5F3F0),
                    modifier = Modifier.size(size * 0.64f)
                )
            }
        }

        EngineType.CODEX -> {
            val containerBg = if (isDark) Color(0xFF111B18) else Color(0xFF10A37F)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(containerBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_engine_codex),
                    contentDescription = contentDescription,
                    tint = if (isDark) Color(0xFF34D399) else Color.White,
                    modifier = Modifier.size(size * 0.64f)
                )
            }
        }
    }
}
