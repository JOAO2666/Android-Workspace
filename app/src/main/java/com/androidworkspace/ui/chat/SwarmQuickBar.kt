package com.androidworkspace.ui.chat

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidworkspace.ui.theme.AgyMotion

/**
 * Quick-command horizontal toolbar above prompt input for Teamwork, Swarm,
 * Workflow, and Multi-Agent slash commands.
 */
@Composable
fun SwarmQuickBar(
    onCommandClick: (String) -> Unit,
    onOpenSwarmBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SwarmChip(
            icon = Icons.Rounded.Forum,
            label = "Swarm Board",
            description = "Open Swarm Board",
            isPrimary = true,
            onClick = onOpenSwarmBoard
        )

        SwarmChip(
            icon = Icons.Rounded.Hub,
            label = "/teamwork",
            onClick = { onCommandClick("/teamwork ") }
        )

        SwarmChip(
            icon = Icons.Rounded.FastForward,
            label = "/teamwork (auto)",
            onClick = { onCommandClick("/teamwork [skip-interview] ") }
        )

        SwarmChip(
            icon = Icons.Rounded.Groups,
            label = "/swarm",
            onClick = { onCommandClick("/swarm ") }
        )

        SwarmChip(
            icon = Icons.Rounded.AccountTree,
            label = "/workflow",
            onClick = { onCommandClick("/workflow ") }
        )

        SwarmChip(
            icon = Icons.Rounded.Architecture,
            label = "/plan",
            onClick = { onCommandClick("/plan ") }
        )

        SwarmChip(
            icon = Icons.Rounded.Bolt,
            label = "/boost",
            onClick = { onCommandClick("/boost ") }
        )
    }
}

@Composable
private fun SwarmChip(
    icon: ImageVector,
    label: String,
    description: String = "$label command",
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val chipCorner by animateDpAsState(
        targetValue = if (isPressed) 12.dp else 20.dp,
        animationSpec = AgyMotion.spatialFast(),
        label = "swarm_chip_corner"
    )

    Box(
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        AssistChip(
            onClick = onClick,
            interactionSource = interactionSource,
            label = {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(AssistChipDefaults.IconSize)
                )
            },
            shape = RoundedCornerShape(chipCorner),
            colors = AssistChipDefaults.assistChipColors(
                containerColor = if (isPrimary) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                labelColor = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                leadingIconContentColor = if (isPrimary) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                }
            ),
            border = null,
            modifier = Modifier.semantics {
                contentDescription = description
            }
        )
    }
}
