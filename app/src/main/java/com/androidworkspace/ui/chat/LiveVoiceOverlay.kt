package com.androidworkspace.ui.chat

import com.androidworkspace.ui.i18n.t
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.androidworkspace.service.voice.LiveVoiceState
import com.androidworkspace.service.voice.LiveVoiceUiState
import com.androidworkspace.service.voice.VoiceAudioRoute
import com.androidworkspace.ui.theme.AgyMotion
import com.androidworkspace.ui.theme.AntigravityLogo
import com.androidworkspace.ui.theme.LocalReducedMotion

@Composable
fun LiveVoiceOverlay(
    state: LiveVoiceUiState,
    onToggleMute: () -> Unit,
    onInterrupt: () -> Unit,
    onSelectRoute: (VoiceAudioRoute) -> Unit,
    onToggleHandsFreeDuplex: () -> Unit,
    onToggleNarrateTools: () -> Unit,
    onRetryStart: () -> Unit,
    onMinimize: () -> Unit,
    onEndSession: () -> Unit,
    onRequestOverlayPermission: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val canDrawOverlays = rememberCanDrawOverlays()
    val reducedMotion = LocalReducedMotion.current
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val prev = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose {
            hostView.keepScreenOn = prev
        }
    }

    var showRouteMenu by remember { mutableStateOf(false) }

    BackHandler(onBack = onMinimize)

    // Render directly inside the Activity window (not a secondary Dialog window) so edge-to-edge
    // WindowInsets.statusBars and WindowInsets.navigationBars are always honored cleanly.
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = onMinimize,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = t("Minimize Live Voice and show chat", "Minimizar Voz ao Vivo"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Voice (/voice live)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = buildString {
                                    append(if (state.handsFreeDuplex) "Duplex: On" else "Duplex: Off")
                                    append(" • ")
                                    append(state.selectedRoute.label)
                                    if (state.isAecActive) append(" • Echo cancel on")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 8.dp, end = 8.dp, top = 4.dp)
                    ) {
                        FilterChip(
                            selected = state.handsFreeDuplex,
                            onClick = onToggleHandsFreeDuplex,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (state.handsFreeDuplex) Icons.Rounded.GraphicEq else Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (state.handsFreeDuplex) "Duplex: On" else "Duplex: Off",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )

                        FilterChip(
                            selected = canDrawOverlays,
                            onClick = {
                                onRequestOverlayPermission?.invoke()
                                    ?: launchOverlayPermissionSettings(context)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (canDrawOverlays) "Float outside app: On" else "Float outside app",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            },
            bottomBar = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout))
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(28.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            // 1. Audio Output Route
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.weight(1f)
                            ) {
                                val routeIcon = when (state.selectedRoute) {
                                    VoiceAudioRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    VoiceAudioRoute.WIRED_HEADSET -> Icons.Rounded.Headset
                                    VoiceAudioRoute.EARPIECE -> Icons.Rounded.PhoneInTalk
                                    VoiceAudioRoute.SPEAKER -> Icons.Rounded.VolumeUp
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    FilledTonalIconButton(
                                        onClick = { showRouteMenu = true },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = routeIcon,
                                            contentDescription = "Audio output: ${state.selectedRoute.label}"
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = state.selectedRoute.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = showRouteMenu,
                                    onDismissRequest = { showRouteMenu = false }
                                ) {
                                    state.availableRoutes.forEach { route ->
                                        val isRouteSelected = route == state.selectedRoute
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = route.label,
                                                    fontWeight = if (isRouteSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            trailingIcon = if (isRouteSelected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else null,
                                            modifier = Modifier.semantics {
                                                selected = isRouteSelected
                                            },
                                            onClick = {
                                                onSelectRoute(route)
                                                showRouteMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // 2. Mute / Unmute Mic
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                FilledIconToggleButton(
                                    checked = state.isMuted,
                                    onCheckedChange = { onToggleMute() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = if (state.isMuted) "Unmute microphone" else "Mute microphone"
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (state.isMuted) "Unmute" else "Mute",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            // 3. Interrupt / Speak Now
                            val canInterrupt = state.state == LiveVoiceState.SPEAKING ||
                                state.state == LiveVoiceState.THINKING
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                FilledTonalIconButton(
                                    onClick = onInterrupt,
                                    enabled = canInterrupt,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FrontHand,
                                        contentDescription = t("Interrupt AI and speak", "Interromper IA e falar")
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = t("Interrupt", "Interromper"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (canInterrupt) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    },
                                    maxLines = 1
                                )
                            }

                            // 4. End Live Session
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                FilledIconButton(
                                    onClick = onEndSession,
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    ),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = t("End Live Voice session", "Encerrar Voz ao Vivo")
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = t("End", "Encerrar"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp)
                ) {
                    LiveVoiceOrb(
                        state = state,
                        reducedMotion = reducedMotion,
                        onClick = {
                            when (state.state) {
                                LiveVoiceState.MUTED -> onToggleMute()
                                LiveVoiceState.SPEAKING,
                                LiveVoiceState.THINKING -> onInterrupt()
                                LiveVoiceState.ERROR -> onRetryStart()
                                else -> Unit
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = state.statusLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    val helperHint = when (state.state) {
                        LiveVoiceState.LISTENING -> "Speak naturally — I'll respond when you pause"
                        LiveVoiceState.THINKING -> "Working on your request..."
                        LiveVoiceState.SPEAKING -> if (state.handsFreeDuplex) {
                            "Start speaking or tap Interrupt to chime in"
                        } else {
                            "Tap Interrupt or the logo to ask a follow-up"
                        }
                        LiveVoiceState.MUTED -> "Microphone is muted — tap Unmute or the logo"
                        LiveVoiceState.INTERRUPTING -> "Switching back to listening..."
                        LiveVoiceState.ERROR -> "Voice couldn't start — check mic permissions"
                        LiveVoiceState.IDLE -> ""
                    }
                    if (helperHint.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = helperHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    AnimatedVisibility(
                        visible = !state.activeToolLabel.isNullOrBlank(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.activeToolLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val noticeText = state.errorMessage ?: state.warningMessage
                    AnimatedVisibility(
                        visible = !noticeText.isNullOrBlank(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val isFatalError = state.errorMessage != null
                        Surface(
                            color = if (isFatalError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (isFatalError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = noticeText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isFatalError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (isFatalError) {
                                    TextButton(onClick = onRetryStart) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveVoiceOrb(
    state: LiveVoiceUiState,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val normalizedMic = ((state.micRmsDb + 55f) / 40f).coerceIn(0f, 1f)
    val smoothMic by animateFloatAsState(
        targetValue = if (state.state == LiveVoiceState.LISTENING) normalizedMic else 0f,
        animationSpec = AgyMotion.specOrSnap(tween(90, easing = FastOutSlowInEasing), reducedMotion),
        label = "orb_mic_level"
    )

    val pulse = if (reducedMotion) {
        1f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "orb_idle_pulse")
        infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orb_pulse"
        ).value
    }

    val scale = when {
        reducedMotion -> 1f
        state.state == LiveVoiceState.LISTENING -> 1f + (smoothMic * 0.24f)
        state.state == LiveVoiceState.SPEAKING -> pulse
        else -> 1f
    }

    val orbRingColor by animateColorAsState(
        targetValue = when (state.state) {
            LiveVoiceState.LISTENING -> MaterialTheme.colorScheme.primaryContainer
            LiveVoiceState.SPEAKING -> MaterialTheme.colorScheme.secondaryContainer
            LiveVoiceState.THINKING,
            LiveVoiceState.INTERRUPTING -> MaterialTheme.colorScheme.tertiaryContainer
            LiveVoiceState.MUTED -> MaterialTheme.colorScheme.surfaceContainerHighest
            LiveVoiceState.ERROR -> MaterialTheme.colorScheme.errorContainer
            LiveVoiceState.IDLE -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        label = "orb_ring_color"
    )

    val orbAccentColor by animateColorAsState(
        targetValue = when (state.state) {
            LiveVoiceState.LISTENING -> MaterialTheme.colorScheme.primary
            LiveVoiceState.SPEAKING -> MaterialTheme.colorScheme.secondary
            LiveVoiceState.THINKING,
            LiveVoiceState.INTERRUPTING -> MaterialTheme.colorScheme.tertiary
            LiveVoiceState.MUTED -> MaterialTheme.colorScheme.onSurfaceVariant
            LiveVoiceState.ERROR -> MaterialTheme.colorScheme.error
            LiveVoiceState.IDLE -> MaterialTheme.colorScheme.onSurface
        },
        label = "orb_accent_color"
    )

    val actionDesc = when (state.state) {
        LiveVoiceState.MUTED -> "Voice muted. Tap to unmute"
        LiveVoiceState.SPEAKING -> "Agent speaking. Tap to interrupt"
        LiveVoiceState.THINKING -> "Agent thinking. Tap to interrupt"
        LiveVoiceState.ERROR -> "Voice error. Tap to retry"
        else -> state.statusLabel
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(188.dp)
    ) {
        // Outer reactive halo
        Box(
            modifier = Modifier
                .size(164.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (state.state == LiveVoiceState.MUTED) 0.25f else 0.45f
                }
                .clip(CircleShape)
                .background(orbRingColor)
        )

        if (state.state == LiveVoiceState.THINKING) {
            CircularProgressIndicator(
                modifier = Modifier.size(144.dp),
                strokeWidth = 3.dp,
                color = orbAccentColor,
                trackColor = orbRingColor.copy(alpha = 0.35f)
            )
        }

        // Medium-big Android Workspace brand logo at center
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(128.dp)
                .clip(CircleShape)
                .background(orbRingColor.copy(alpha = 0.85f))
                .clickable(onClick = onClick)
                .semantics {
                    contentDescription = actionDesc
                    role = Role.Button
                }
        ) {
            AntigravityLogo(
                size = 84.dp,
                contentDescription = null
            )

            // Small non-obstructive status badge when muted or in error state
            if (state.state == LiveVoiceState.MUTED || state.state == LiveVoiceState.ERROR) {
                Surface(
                    color = if (state.state == LiveVoiceState.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = CircleShape,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.state == LiveVoiceState.ERROR) {
                                Icons.Rounded.ErrorOutline
                            } else {
                                Icons.Rounded.MicOff
                            },
                            contentDescription = null,
                            tint = if (state.state == LiveVoiceState.ERROR) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberCanDrawOverlays(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canDrawOverlays by remember(context) {
        mutableStateOf(
            runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        )
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return canDrawOverlays
}

private fun launchOverlayPermissionSettings(context: Context) {
    val isActivityHost = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .any { it is Activity }
    val packageUri = Uri.parse("package:${context.packageName}")
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri).apply {
        if (!isActivityHost) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        runCatching {
            val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                if (!isActivityHost) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(fallback)
        }
    }
}

@Composable
private fun OverlayPermissionAssistChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val chipCorner by animateDpAsState(
        targetValue = if (isPressed) 12.dp else 20.dp,
        animationSpec = AgyMotion.spatialFast(),
        label = "overlay_perm_chip_corner"
    )
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        AssistChip(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(chipCorner),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = t("Float outside app", "Flutuar fora do app"),
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                labelColor = MaterialTheme.colorScheme.onSurface,
                leadingIconContentColor = MaterialTheme.colorScheme.primary
            ),
            border = null
        )
    }
}

/**
 * Compact rounded-square Voice Orb for minimized mode (ChatGPT / Gemini style).
 * Pulses with mic RMS or speaking state and expands back to full-screen Live Voice on tap.
 */
@Composable
fun MinimizedVoiceLogoOrb(
    state: LiveVoiceUiState,
    onExpand: (() -> Unit)?,
    orbSize: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val normalizedMic = ((state.micRmsDb + 55f) / 45f).coerceIn(0f, 1f)
    val ambientPulse = if (reducedMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "mini_voice_orb")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (state.state) {
                        LiveVoiceState.SPEAKING -> 700
                        LiveVoiceState.THINKING -> 900
                        else -> 1300
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mini_orb_pulse"
        ).value
    }

    val scaleTarget = when {
        reducedMotion || state.isMuted -> 1f
        state.state == LiveVoiceState.SPEAKING -> 1f + ambientPulse * 0.08f
        state.state == LiveVoiceState.LISTENING -> 1f + (normalizedMic * 0.12f).coerceAtLeast(ambientPulse * 0.03f)
        state.state == LiveVoiceState.THINKING -> 1f + ambientPulse * 0.05f
        else -> 1f
    }
    val orbScale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = AgyMotion.quickBounce(),
        label = "mini_orb_scale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            state.isMuted || state.state == LiveVoiceState.MUTED ->
                MaterialTheme.colorScheme.surfaceContainerHighest
            state.state == LiveVoiceState.LISTENING -> MaterialTheme.colorScheme.primaryContainer
            state.state == LiveVoiceState.SPEAKING -> MaterialTheme.colorScheme.tertiaryContainer
            state.state == LiveVoiceState.THINKING || state.state == LiveVoiceState.INTERRUPTING ->
                MaterialTheme.colorScheme.secondaryContainer
            state.state == LiveVoiceState.ERROR -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AgyMotion.effectsDefault(),
        label = "mini_orb_color"
    )

    val cornerRadius = (orbSize.value * 0.34f).dp
    val orbShape = RoundedCornerShape(cornerRadius)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .graphicsLayer {
                scaleX = orbScale
                scaleY = orbScale
            }
            .clip(orbShape)
            .background(containerColor)
            .then(
                if (onExpand != null) {
                    Modifier
                        .clickable(onClick = onExpand)
                        .semantics {
                            contentDescription = "Live Voice ${state.statusLabel}. Tap to expand"
                            role = Role.Button
                        }
                } else {
                    Modifier
                }
            )
    ) {
        AntigravityLogo(
            size = (orbSize.value * 0.62f).dp,
            contentDescription = null
        )
    }
}

/**
 * Material 3 Expressive minimized Voice Mode dock shown in place of the Chat input bar:
 * features a tonal live-status card with reactive waveform bars and a labeled M3 action bar.
 */
@Composable
fun MinimizedVoiceComposerDock(
    state: LiveVoiceUiState,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onUploadImage: () -> Unit,
    onEndSession: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestOverlayPermission: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val canDrawOverlays = rememberCanDrawOverlays()

    val (badgeBg, badgeFg, badgeLabel) = when (state.state) {
        LiveVoiceState.LISTENING -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "LISTENING"
        )
        LiveVoiceState.SPEAKING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "SPEAKING"
        )
        LiveVoiceState.THINKING, LiveVoiceState.INTERRUPTING -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "THINKING"
        )
        LiveVoiceState.MUTED -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "MUTED"
        )
        LiveVoiceState.ERROR -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "ERROR"
        )
        LiveVoiceState.IDLE -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "READY"
        )
    }

    val muteCorner by animateDpAsState(
        targetValue = if (state.isMuted) 12.dp else 18.dp,
        animationSpec = AgyMotion.spatialFast(),
        label = "dock_mute_corner"
    )
    val muteContainerColor by animateColorAsState(
        targetValue = if (state.isMuted) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AgyMotion.effectsFast(),
        label = "dock_mute_bg"
    )
    val muteContentColor by animateColorAsState(
        targetValue = if (state.isMuted) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = AgyMotion.effectsFast(),
        label = "dock_mute_fg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = null,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onExpand)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = "Expand Live Voice: ${state.statusLabel}"
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                MinimizedVoiceLogoOrb(
                    state = state,
                    onExpand = null,
                    orbSize = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = badgeBg
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = state.activeToolLabel?.let { "Running $it" } ?: state.statusLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (state.state == LiveVoiceState.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniVoiceWaveformBars(state = state)
                        val subtitleText = when (state.state) {
                            LiveVoiceState.IDLE -> "Tap to expand"
                            else -> if (canDrawOverlays) {
                                "${state.selectedRoute.label} • Over-app ready"
                            } else {
                                state.selectedRoute.label
                            }
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleMute()
                },
                shape = RoundedCornerShape(muteCorner),
                colors = ButtonDefaults.buttonColors(
                    containerColor = muteContainerColor,
                    contentColor = muteContentColor
                ),
                border = null,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.isMuted) "Unmute" else "Mute",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onUploadImage,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = t("Image", "Foto"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onEndSession,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = t("End", "Encerrar"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        AnimatedVisibility(
            visible = !canDrawOverlays,
            enter = if (reducedMotion) fadeIn(tween(120)) else fadeIn(AgyMotion.effectsFast()) + expandVertically(AgyMotion.spatialDefault()),
            exit = if (reducedMotion) fadeOut(tween(120)) else fadeOut(AgyMotion.effectsFast()) + shrinkVertically(AgyMotion.spatialDefault())
        ) {
            OverlayPermissionAssistChip(
                onClick = {
                    onRequestOverlayPermission?.invoke() ?: launchOverlayPermissionSettings(context)
                }
            )
        }
    }
}

@Composable
private fun MiniVoiceWaveformBars(state: LiveVoiceUiState) {
    val reducedMotion = LocalReducedMotion.current
    val normalizedMic = ((state.micRmsDb + 55f) / 45f).coerceIn(0f, 1f)
    val effectiveState = if (state.isMuted) LiveVoiceState.MUTED else state.state
    val barColor = when (effectiveState) {
        LiveVoiceState.LISTENING -> MaterialTheme.colorScheme.primary
        LiveVoiceState.SPEAKING -> MaterialTheme.colorScheme.tertiary
        LiveVoiceState.THINKING, LiveVoiceState.INTERRUPTING -> MaterialTheme.colorScheme.secondary
        LiveVoiceState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }

    val pulse = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "mini_wave")
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mini_wave_pulse"
        ).value
    }

    val weights = listOf(0.45f, 0.85f, 1.0f, 0.7f, 0.4f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(14.dp)
    ) {
        weights.forEachIndexed { idx, w ->
            val targetFraction = when (effectiveState) {
                LiveVoiceState.LISTENING -> (0.22f + (normalizedMic * 0.78f).coerceAtLeast(pulse * 0.20f) * w).coerceIn(0.2f, 1f)
                LiveVoiceState.SPEAKING -> (0.28f + pulse * 0.72f * if (idx % 2 == 0) w else (1.15f - w)).coerceIn(0.22f, 1f)
                LiveVoiceState.THINKING, LiveVoiceState.INTERRUPTING -> (0.25f + pulse * 0.45f * w).coerceIn(0.2f, 0.8f)
                else -> 0.22f
            }
            val heightDp by animateDpAsState(
                targetValue = (14f * targetFraction).dp,
                animationSpec = AgyMotion.specOrSnap(tween(90, easing = FastOutSlowInEasing), reducedMotion),
                label = "mini_wave_bar_$idx"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(heightDp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

/**
 * Compact floating Voice pill shown on non-Chat tabs (Workspaces, Terminal, Settings)
 * when Live Voice is minimized so users can keep talking while browsing code.
 */
@Composable
fun MinimizedVoiceFloatingPill(
    state: LiveVoiceUiState,
    onExpand: () -> Unit,
    onToggleMute: () -> Unit,
    onEndSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val muteCorner by animateDpAsState(
        targetValue = if (state.isMuted) 12.dp else 20.dp,
        animationSpec = AgyMotion.spatialFast(),
        label = "floating_pill_mute_corner"
    )
    val muteContainerColor by animateColorAsState(
        targetValue = if (state.isMuted) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AgyMotion.effectsFast(),
        label = "floating_pill_mute_bg"
    )
    val muteContentColor by animateColorAsState(
        targetValue = if (state.isMuted) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = AgyMotion.effectsFast(),
        label = "floating_pill_mute_fg"
    )
    val muteInteractionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = null,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(onClick = onExpand)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = "Expand Live Voice: ${state.statusLabel}"
                    }
                    .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
            ) {
                MinimizedVoiceLogoOrb(
                    state = state,
                    onExpand = null,
                    orbSize = 36.dp
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.widthIn(max = 128.dp)
                ) {
                    Text(
                        text = state.statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (state.state == LiveVoiceState.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    MiniVoiceWaveformBars(state = state)
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(muteCorner + 4.dp))
                    .toggleable(
                        value = state.isMuted,
                        interactionSource = muteInteractionSource,
                        indication = LocalIndication.current,
                        role = Role.Switch,
                        onValueChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMute()
                        }
                    )
                    .semantics {
                        contentDescription = if (state.isMuted) "Unmute microphone" else "Mute microphone"
                        stateDescription = if (state.isMuted) "Muted" else "Unmuted"
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(muteCorner),
                    color = muteContainerColor,
                    contentColor = muteContentColor,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEndSession)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Disconnect Live Voice"
                    }
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
