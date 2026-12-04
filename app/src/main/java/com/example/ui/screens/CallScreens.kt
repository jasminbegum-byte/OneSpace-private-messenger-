package com.example.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.i18n.LocalStrings
import com.example.ui.components.Base64Avatar
import com.example.ui.components.ScreenSecurityEffect
import com.example.ui.theme.OneSpaceNavy
import com.example.ui.theme.OneSpaceNavyDeep
import com.example.ui.theme.OneSpaceSkyBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusRejected
import com.example.ui.viewmodel.ActiveCallUiState
import org.webrtc.SurfaceViewRenderer
import java.util.Locale

private fun formatDuration(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Composable
fun IncomingAudioCallScreen(
    call: CallSession?,
    screenshotProtection: Boolean,
    onAccept: (CallSession) -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current

    LaunchedEffect(call?.status) {
        if (call != null && (call.parsedStatus == CallStatus.ENDED ||
                call.parsedStatus == CallStatus.REJECTED ||
                call.parsedStatus == CallStatus.MISSED)
        ) {
            onDismiss()
        }
    }

    CallIncomingScaffold(
        title = strings.incomingAudioCall,
        callerName = call?.callerName ?: "OneSpace",
        onAccept = { call?.let(onAccept) },
        onReject = {
            call?.let { onReject(it.id) }
            onDismiss()
        }
    )
}

@Composable
fun IncomingVideoCallScreen(
    call: CallSession?,
    screenshotProtection: Boolean,
    onAccept: (CallSession) -> Unit,
    onReject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current

    LaunchedEffect(call?.status) {
        if (call != null && (call.parsedStatus == CallStatus.ENDED ||
                call.parsedStatus == CallStatus.REJECTED ||
                call.parsedStatus == CallStatus.MISSED)
        ) {
            onDismiss()
        }
    }

    CallIncomingScaffold(
        title = strings.incomingVideoCall,
        callerName = call?.callerName ?: "OneSpace",
        onAccept = { call?.let(onAccept) },
        onReject = {
            call?.let { onReject(it.id) }
            onDismiss()
        }
    )
}

@Composable
private fun CallIncomingScaffold(
    title: String,
    callerName: String,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val strings = LocalStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(OneSpaceNavyDeep, OneSpaceNavy)))
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = OneSpaceSkyBlue.copy(alpha = 0.2f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = title,
                    color = OneSpaceSkyBlue,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(28.dp))
            Base64Avatar(base64 = "", displayName = callerName, size = 120.dp, online = true)
            Spacer(Modifier.height(20.dp))
            Text(
                text = callerName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = onReject,
                colors = ButtonDefaults.buttonColors(containerColor = StatusRejected),
                shape = CircleShape,
                modifier = Modifier
                    .height(56.dp)
                    .testTag("reject_call_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = strings.rejectCall)
                Spacer(Modifier.width(8.dp))
                Text(strings.rejectCall, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                shape = CircleShape,
                modifier = Modifier
                    .height(56.dp)
                    .testTag("accept_call_button")
            ) {
                Icon(Icons.Default.Call, contentDescription = strings.acceptCall)
                Spacer(Modifier.width(8.dp))
                Text(strings.acceptCall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ActiveAudioCallScreen(
    callId: String,
    callSession: CallSession?,
    callUiState: ActiveCallUiState,
    screenshotProtection: Boolean,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: (String) -> Unit,
    onCallEnded: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current

    LaunchedEffect(callSession?.status) {
        if (callSession != null && (callSession.parsedStatus == CallStatus.ENDED ||
                callSession.parsedStatus == CallStatus.REJECTED ||
                callSession.parsedStatus == CallStatus.MISSED)
        ) {
            onCallEnded()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(OneSpaceNavyDeep, OneSpaceNavy)))
            .safeDrawingPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.activeAudioCall,
                style = MaterialTheme.typography.labelLarge,
                color = OneSpaceSkyBlue
            )
            Spacer(Modifier.height(24.dp))
            Base64Avatar(
                base64 = "",
                displayName = callUiState.peerName.ifBlank { callSession?.calleeName ?: "OneSpace" },
                size = 128.dp,
                online = true
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = callUiState.peerName.ifBlank { callSession?.calleeName ?: "OneSpace" },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${callUiState.connectionState} • ${formatDuration(callUiState.durationSeconds)}",
                style = MaterialTheme.typography.titleMedium,
                color = OneSpaceSkyBlue
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = onToggleMute,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (callUiState.isMuted) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f),
                    contentColor = if (callUiState.isMuted) OneSpaceNavyDeep else Color.White
                ),
                modifier = Modifier.size(56.dp).testTag("call_mute_button")
            ) {
                Icon(
                    imageVector = if (callUiState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (callUiState.isMuted) strings.unmuteMic else strings.muteMic
                )
            }

            FilledIconButton(
                onClick = {
                    onEndCall(callId)
                    onCallEnded()
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = StatusRejected,
                    contentColor = Color.White
                ),
                modifier = Modifier.size(68.dp).testTag("end_audio_call_button")
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = strings.endCall, modifier = Modifier.size(30.dp))
            }

            FilledIconButton(
                onClick = onToggleSpeaker,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (callUiState.isSpeakerOn) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f),
                    contentColor = if (callUiState.isSpeakerOn) OneSpaceNavyDeep else Color.White
                ),
                modifier = Modifier.size(56.dp).testTag("call_speaker_button")
            ) {
                Icon(
                    imageVector = if (callUiState.isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                    contentDescription = if (callUiState.isSpeakerOn) strings.speakerOn else strings.speakerOff
                )
            }
        }
    }
}

@Composable
fun ActiveVideoCallScreen(
    callId: String,
    callSession: CallSession?,
    callUiState: ActiveCallUiState,
    screenshotProtection: Boolean,
    attachRenderers: (SurfaceViewRenderer?, SurfaceViewRenderer?) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleLowBandwidth: () -> Unit,
    onEndCall: (String) -> Unit,
    onCallEnded: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    var localRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    var remoteRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    LaunchedEffect(callSession?.status) {
        if (callSession != null && (callSession.parsedStatus == CallStatus.ENDED ||
                callSession.parsedStatus == CallStatus.REJECTED ||
                callSession.parsedStatus == CallStatus.MISSED)
        ) {
            onCallEnded()
        }
    }

    LaunchedEffect(localRenderer, remoteRenderer) {
        if (localRenderer != null || remoteRenderer != null) {
            attachRenderers(localRenderer, remoteRenderer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { localRenderer?.release() }
            runCatching { remoteRenderer?.release() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OneSpaceNavyDeep)
            .safeDrawingPadding()
    ) {
        // Remote full-screen video renderer
        AndroidView(
            factory = { ctx ->
                SurfaceViewRenderer(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    remoteRenderer = this
                }
            },
            modifier = Modifier.fillMaxSize().testTag("remote_video_surface")
        )

        // Top call info overlay
        Surface(
            color = Color.Black.copy(alpha = 0.5f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(
                    text = callUiState.peerName.ifBlank { callSession?.calleeName ?: "OneSpace" },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${callUiState.connectionState} • ${formatDuration(callUiState.durationSeconds)}",
                    color = OneSpaceSkyBlue,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Local picture-in-picture renderer
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(width = 112.dp, height = 156.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        setZOrderMediaOverlay(true)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        localRenderer = this
                    }
                },
                modifier = Modifier.fillMaxSize().testTag("local_video_surface")
            )
        }

        // Bottom controls
        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleMute,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (callUiState.isMuted) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.size(48.dp).testTag("video_mute_button")
                ) {
                    Icon(
                        imageVector = if (callUiState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = strings.muteMic,
                        tint = Color.White
                    )
                }

                FilledIconButton(
                    onClick = onToggleCamera,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (!callUiState.isCameraEnabled) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.size(48.dp).testTag("video_camera_toggle_button")
                ) {
                    Icon(
                        imageVector = if (callUiState.isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = strings.cameraOn,
                        tint = Color.White
                    )
                }

                FilledIconButton(
                    onClick = onSwitchCamera,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp).testTag("video_flip_camera_button")
                ) {
                    Icon(Icons.Default.Cameraswitch, contentDescription = strings.switchCamera, tint = Color.White)
                }

                FilledIconButton(
                    onClick = onToggleSpeaker,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (callUiState.isSpeakerOn) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.size(48.dp).testTag("video_speaker_button")
                ) {
                    Icon(
                        imageVector = if (callUiState.isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = strings.speakerOn,
                        tint = Color.White
                    )
                }

                FilledIconButton(
                    onClick = onToggleLowBandwidth,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (callUiState.isLowBandwidth) OneSpaceSkyBlue else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.size(48.dp).testTag("video_low_bandwidth_button")
                ) {
                    Icon(Icons.Default.DataSaverOn, contentDescription = strings.lowBandwidthMode, tint = Color.White)
                }

                FilledIconButton(
                    onClick = {
                        onEndCall(callId)
                        onCallEnded()
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = StatusRejected),
                    modifier = Modifier.size(54.dp).testTag("end_video_call_button")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = strings.endCall, tint = Color.White)
                }
            }
        }
    }
}
