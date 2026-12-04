package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.model.DownloadRequest
import com.example.data.model.DownloadRequestStatus
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.i18n.LocalStrings
import com.example.ui.components.Base64Thumbnail
import com.example.ui.components.OneSpaceTopBar
import com.example.ui.components.ScreenSecurityEffect
import com.example.ui.theme.OneSpaceNavyDeep
import com.example.ui.theme.OneSpaceSkyBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected

@Composable
fun PhotoGalleryScreen(
    mediaItems: List<MediaItem>,
    conversationId: String,
    screenshotProtection: Boolean,
    onOpenPhoto: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val photos = remember(mediaItems, conversationId) {
        mediaItems.filter {
            it.parsedMediaType == MediaType.PHOTO &&
                (conversationId.isBlank() || it.conversationId == conversationId)
        }
    }

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.photoGalleryTitle, onBack = onBack) }
    ) { innerPadding ->
        if (photos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.noDataAvailable,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(photos, key = { it.id }) { photo ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPhoto(photo.id) }
                            .testTag("gallery_photo_${photo.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                Base64Thumbnail(
                                    base64 = photo.thumbnailBase64,
                                    contentDescription = photo.senderName,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (photo.requiresOwnerApproval) {
                                    Surface(
                                        color = OneSpaceNavyDeep.copy(alpha = 0.8f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = strings.ownerPhotoNotice,
                                            tint = OneSpaceSkyBlue,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = photo.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoPreviewScreen(
    mediaItem: MediaItem?,
    currentUserId: String,
    isOwner: Boolean,
    latestDownloadRequest: DownloadRequest?,
    screenshotProtection: Boolean,
    onRequestDownload: (MediaItem) -> Unit,
    onDownloadApproved: (MediaItem, DownloadRequest?) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.photoPreviewTitle, onBack = onBack) }
    ) { innerPadding ->
        if (mediaItem == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = OneSpaceNavyDeep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                ) {
                    Base64Thumbnail(
                        base64 = mediaItem.encryptedDataBase64.ifBlank { mediaItem.thumbnailBase64 },
                        contentDescription = strings.photoPreviewTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                Spacer(Modifier.height(16.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = mediaItem.senderName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        val sizeKb = (mediaItem.fileSizeBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "$sizeKb KB • ${mediaItem.mimeType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val canDirectSave = isOwner || !mediaItem.requiresOwnerApproval || mediaItem.senderId == currentUserId

                        if (!canDirectSave) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = OneSpaceSkyBlue.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = OneSpaceSkyBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.ownerPhotoNotice, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        when {
                            canDirectSave -> {
                                Button(
                                    onClick = { onDownloadApproved(mediaItem, null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("direct_download_photo_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.downloadApprovedAction, fontWeight = FontWeight.Bold)
                                }
                            }
                            latestDownloadRequest == null || latestDownloadRequest.parsedStatus == DownloadRequestStatus.CONSUMED -> {
                                Button(
                                    onClick = { onRequestDownload(mediaItem) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OneSpaceSkyBlue,
                                        contentColor = OneSpaceNavyDeep
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("request_photo_download_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.requestDownload, fontWeight = FontWeight.Bold)
                                }
                            }
                            latestDownloadRequest.parsedStatus == DownloadRequestStatus.PENDING -> {
                                Surface(
                                    color = StatusPending.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.HourglassTop, contentDescription = null, tint = StatusPending)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = strings.downloadPending,
                                            color = StatusPending,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            latestDownloadRequest.parsedStatus == DownloadRequestStatus.APPROVED -> {
                                Button(
                                    onClick = { onDownloadApproved(mediaItem, latestDownloadRequest) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("execute_approved_download_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.downloadApprovedAction, fontWeight = FontWeight.Bold)
                                }
                            }
                            latestDownloadRequest.parsedStatus == DownloadRequestStatus.REJECTED -> {
                                Surface(
                                    color = StatusRejected.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Block, contentDescription = null, tint = StatusRejected)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = strings.downloadRejectedBadge,
                                            color = StatusRejected,
                                            fontWeight = FontWeight.SemiBold
                                        )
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
fun VideoGalleryScreen(
    mediaItems: List<MediaItem>,
    conversationId: String,
    screenshotProtection: Boolean,
    onOpenVideo: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val videos = remember(mediaItems, conversationId) {
        mediaItems.filter {
            it.parsedMediaType == MediaType.VIDEO &&
                (conversationId.isBlank() || it.conversationId == conversationId)
        }
    }

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.videoGalleryTitle, onBack = onBack) }
    ) { innerPadding ->
        if (videos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.noDataAvailable,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(videos, key = { it.id }) { video ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenVideo(video.id) }
                            .testTag("gallery_video_${video.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f),
                                contentAlignment = Alignment.Center
                            ) {
                                Base64Thumbnail(
                                    base64 = video.thumbnailBase64,
                                    contentDescription = strings.videoPlayerTitle,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Icon(
                                    imageVector = Icons.Default.PlayCircle,
                                    contentDescription = strings.videoPlayerTitle,
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = video.senderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${video.durationMs / 1000L}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OneSpaceSkyBlue
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerScreen(
    mediaItem: MediaItem?,
    screenshotProtection: Boolean,
    resolveUri: suspend (MediaItem) -> Uri?,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val context = LocalContext.current
    var resolvedUri by remember(mediaItem?.id) { mutableStateOf<Uri?>(null) }

    LaunchedEffect(mediaItem?.id) {
        if (mediaItem != null) {
            resolvedUri = resolveUri(mediaItem)
        }
    }

    val exoPlayer = remember(context, resolvedUri) {
        resolvedUri?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(ExoMediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer?.release()
        }
    }

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.videoPlayerTitle, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OneSpaceNavyDeep)
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (exoPlayer == null) {
                CircularProgressIndicator(color = OneSpaceSkyBlue)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = mediaItem?.senderName ?: strings.videoPlayerTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("exo_player_view")
                )
            }
        }
    }
}
