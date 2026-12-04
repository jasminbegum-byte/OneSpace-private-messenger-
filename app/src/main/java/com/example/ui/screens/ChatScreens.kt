package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PendingMessageEntity
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.i18n.LocalStrings
import com.example.ui.components.Base64Avatar
import com.example.ui.components.Base64Thumbnail
import com.example.ui.components.OneSpaceTopBar
import com.example.ui.components.ScreenSecurityEffect
import com.example.ui.theme.BubbleIncomingDark
import com.example.ui.theme.BubbleIncomingLight
import com.example.ui.theme.BubbleOutgoingDark
import com.example.ui.theme.BubbleOutgoingLight
import com.example.ui.theme.OneSpaceNavy
import com.example.ui.theme.OneSpaceSkyBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainChatScreen(
    currentUserId: String,
    isOwner: Boolean,
    myProfile: UserProfile?,
    membersState: UiState<List<UserProfile>>,
    conversationsState: UiState<List<Conversation>>,
    pendingApprovalCount: Int,
    pendingDownloadCount: Int,
    screenshotProtection: Boolean,
    onOpenConversation: (conversationId: String, peerUid: String, peerName: String) -> Unit,
    onStartChatWithMember: suspend (UserProfile) -> Result<String>,
    onStartAudioCall: (UserProfile) -> Unit,
    onStartVideoCall: (UserProfile) -> Unit,
    onOpenPhotoGallery: () -> Unit,
    onOpenVideoGallery: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenOwnerDashboard: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val members = (membersState as? UiState.Success)?.data.orEmpty().filter { it.uid != currentUserId }
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val ownerBadgeTotal = pendingApprovalCount + pendingDownloadCount

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.safeDrawingPadding()
                ) {
                    NavigationRailItem(
                        selected = true,
                        onClick = {},
                        icon = { Icon(Icons.Default.Lock, contentDescription = strings.chatsTitle) },
                        label = { Text(strings.chatsTitle) }
                    )
                    NavigationRailItem(
                        selected = false,
                        onClick = onOpenPhotoGallery,
                        icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = strings.photoGalleryTitle) },
                        label = { Text(strings.photoGalleryTitle) }
                    )
                    NavigationRailItem(
                        selected = false,
                        onClick = onOpenVideoGallery,
                        icon = { Icon(Icons.Default.VideoLibrary, contentDescription = strings.videoGalleryTitle) },
                        label = { Text(strings.videoGalleryTitle) }
                    )
                    if (isOwner) {
                        NavigationRailItem(
                            selected = false,
                            onClick = onOpenOwnerDashboard,
                            icon = {
                                BadgedBox(badge = { if (ownerBadgeTotal > 0) Badge { Text("$ownerBadgeTotal") } }) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = strings.ownerDashboardTitle)
                                }
                            },
                            label = { Text(strings.roleOwner) }
                        )
                    }
                    NavigationRailItem(
                        selected = false,
                        onClick = onOpenPrivacy,
                        icon = { Icon(Icons.Default.Security, contentDescription = strings.privacySettingsTitle) },
                        label = { Text(strings.privacySettingsTitle) }
                    )
                }
            }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Base64Avatar(
                                    base64 = myProfile?.avatarBase64.orEmpty(),
                                    displayName = myProfile?.displayName ?: "OneSpace",
                                    size = 38.dp,
                                    online = true
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = myProfile?.displayName ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isOwner) {
                                IconButton(
                                    onClick = onOpenOwnerDashboard,
                                    modifier = Modifier.testTag("open_owner_dashboard_button")
                                ) {
                                    BadgedBox(badge = { if (ownerBadgeTotal > 0) Badge { Text("$ownerBadgeTotal") } }) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = strings.ownerDashboardTitle)
                                    }
                                }
                            }
                            IconButton(
                                onClick = onOpenPrivacy,
                                modifier = Modifier.testTag("open_privacy_button")
                            ) {
                                Icon(Icons.Default.Security, contentDescription = strings.privacySettingsTitle)
                            }
                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("open_profile_button")
                            ) {
                                Icon(Icons.Default.Person, contentDescription = strings.profileTitle)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(
                                selected = true,
                                onClick = {},
                                icon = { Icon(Icons.Default.Lock, contentDescription = strings.chatsTitle) },
                                label = { Text(strings.chatsTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_chats_tab")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = onOpenPhotoGallery,
                                icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = strings.photoGalleryTitle) },
                                label = { Text(strings.photoGalleryTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_photos_tab")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = onOpenVideoGallery,
                                icon = { Icon(Icons.Default.VideoLibrary, contentDescription = strings.videoGalleryTitle) },
                                label = { Text(strings.videoGalleryTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_videos_tab")
                            )
                            if (isOwner) {
                                NavigationBarItem(
                                    selected = false,
                                    onClick = onOpenOwnerDashboard,
                                    icon = {
                                        BadgedBox(badge = { if (ownerBadgeTotal > 0) Badge { Text("$ownerBadgeTotal") } }) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = strings.ownerDashboardTitle)
                                        }
                                    },
                                    label = { Text(strings.roleOwner, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_owner_tab")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = strings.membersOnlineHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        if (members.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noConversationsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(members, key = { it.uid }) { member ->
                                    Card(
                                        onClick = {
                                            scope.launch {
                                                onStartChatWithMember(member).onSuccess { convId ->
                                                    onOpenConversation(convId, member.uid, member.displayName)
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.width(172.dp).testTag("member_card_${member.uid}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Base64Avatar(
                                                base64 = member.avatarBase64,
                                                displayName = member.displayName,
                                                size = 52.dp,
                                                online = member.online
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = member.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                IconButton(
                                                    onClick = { onStartAudioCall(member) },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(Icons.Default.Call, contentDescription = strings.activeAudioCall, tint = OneSpaceSkyBlue)
                                                }
                                                IconButton(
                                                    onClick = { onStartVideoCall(member) },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(Icons.Default.VideoCall, contentDescription = strings.activeVideoCall, tint = OneSpaceNavy)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.chatsTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (conversationsState is UiState.Loading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (conversations.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noConversationsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(conversations, key = { it.id }) { conv ->
                            val peerUid = conv.participantUids.firstOrNull { it != currentUserId }.orEmpty()
                            val peer = members.firstOrNull { it.uid == peerUid }
                            val unread = conv.unreadCounts[currentUserId] ?: 0L
                            Card(
                                onClick = {
                                    onOpenConversation(conv.id, peerUid, peer?.displayName ?: conv.title)
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth().testTag("conversation_card_${conv.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Base64Avatar(
                                        base64 = peer?.avatarBase64.orEmpty(),
                                        displayName = peer?.displayName ?: conv.title,
                                        size = 48.dp,
                                        online = peer?.online
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = peer?.displayName ?: conv.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = conv.lastMessagePreview.ifBlank { strings.startChatWithMember },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (unread > 0L) {
                                        Surface(
                                            color = OneSpaceSkyBlue,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = unread.toString(),
                                                color = Color.Black,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IndividualChatScreen(
    conversationId: String,
    peerUid: String,
    peerName: String,
    currentUserId: String,
    peerProfile: UserProfile?,
    members: List<UserProfile>,
    messages: List<ChatMessage>,
    pendingMessages: List<PendingMessageEntity>,
    uploadProgress: Float?,
    screenshotProtection: Boolean,
    blockCopyPaste: Boolean,
    decryptMessage: (ChatMessage) -> String,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onSendText: (String) -> Unit,
    onRetrySync: () -> Unit,
    onSendPhoto: (Uri) -> Unit,
    onSendVideo: (Uri) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onOpenPhotoPreview: (String) -> Unit,
    onOpenVideoPlayer: (String) -> Unit,
    onStartAudioCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    var inputText by remember { mutableStateOf("") }
    var deleteTargetId by remember { mutableStateOf<String?>(null) }
    var copyGuardHint by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onSendPhoto) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onSendVideo) }

    LaunchedEffect(messages.size) {
        onMarkRead(messages)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            OneSpaceTopBar(
                title = peerProfile?.displayName ?: peerName,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onStartAudioCall,
                        modifier = Modifier.testTag("chat_audio_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = strings.activeAudioCall)
                    }
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(Icons.Default.VideoCall, contentDescription = strings.activeVideoCall)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .imePadding()
                .navigationBarsPadding()
        ) {
            if (uploadProgress != null) {
                LinearProgressIndicator(
                    progress = { uploadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (pendingMessages.isNotEmpty()) {
                Surface(
                    color = StatusPending.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = StatusPending, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${pendingMessages.size} • ${strings.offlineQueuedBadge}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetrySync, modifier = Modifier.testTag("retry_sync_button")) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.retrySync)
                        }
                    }
                }
            }

            if (copyGuardHint) {
                Surface(
                    color = OneSpaceSkyBlue.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.copyDisabledToast,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == currentUserId
                    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
                    val bubbleColor = when {
                        isMine && isDark -> BubbleOutgoingDark
                        isMine -> BubbleOutgoingLight
                        isDark -> BubbleIncomingDark
                        else -> BubbleIncomingLight
                    }
                    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                    val timeText = msg.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: "--:--"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        // Text is NOT inside SelectionContainer so copying is prevented on protected screens
                        Surface(
                            color = bubbleColor,
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMine) 18.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 18.dp
                            ),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .combinedClickable(
                                    onClick = {
                                        if (msg.parsedType == MessageType.PHOTO && msg.mediaId.isNotBlank() && !msg.deletedForAll) {
                                            onOpenPhotoPreview(msg.mediaId)
                                        } else if (msg.parsedType == MessageType.VIDEO && msg.mediaId.isNotBlank() && !msg.deletedForAll) {
                                            onOpenVideoPlayer(msg.mediaId)
                                        } else if (blockCopyPaste) {
                                            copyGuardHint = true
                                        }
                                    },
                                    onLongClick = {
                                        if (isMine && !msg.deletedForAll) {
                                            deleteTargetId = msg.id
                                        } else if (blockCopyPaste) {
                                            copyGuardHint = true
                                        }
                                    }
                                )
                                .testTag("message_bubble_${msg.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (msg.deletedForAll) {
                                    Text(
                                        text = strings.messageDeletedPlaceholder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        color = textColor.copy(alpha = 0.7f)
                                    )
                                } else {
                                    when (msg.parsedType) {
                                        MessageType.PHOTO -> {
                                            Base64Thumbnail(
                                                base64 = msg.mediaThumbBase64,
                                                contentDescription = strings.photoPreviewTitle,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(170.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = msg.ciphertext,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = textColor
                                            )
                                        }
                                        MessageType.VIDEO -> {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(170.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Base64Thumbnail(
                                                    base64 = msg.mediaThumbBase64,
                                                    contentDescription = strings.videoPlayerTitle,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.PlayCircle,
                                                    contentDescription = strings.videoPlayerTitle,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(48.dp)
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = msg.ciphertext,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = textColor
                                            )
                                        }
                                        else -> {
                                            Text(
                                                text = decryptMessage(msg),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(
                                        text = timeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.7f)
                                    )
                                    if (isMine) {
                                        Spacer(Modifier.width(4.dp))
                                        val readCount = msg.readBy.count { it != currentUserId }
                                        val deliveredCount = msg.deliveredTo.count { it != currentUserId }
                                        val statusIcon = when {
                                            readCount > 0 || msg.parsedStatus == DeliveryStatus.READ -> Icons.Default.DoneAll
                                            deliveredCount > 0 || msg.parsedStatus == DeliveryStatus.DELIVERED -> Icons.Default.DoneAll
                                            else -> Icons.Default.Done
                                        }
                                        val statusTint = if (readCount > 0 || msg.parsedStatus == DeliveryStatus.READ) {
                                            OneSpaceSkyBlue
                                        } else {
                                            textColor.copy(alpha = 0.7f)
                                        }
                                        Icon(
                                            imageVector = statusIcon,
                                            contentDescription = msg.deliveryStatus,
                                            tint = statusTint,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(pendingMessages, key = { it.localId }) { pending ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            color = OneSpaceNavy.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(pending.plaintext, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = StatusPending, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(pending.status, color = StatusPending, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Input bar
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("pick_photo_button")
                    ) {
                        Icon(Icons.Default.Photo, contentDescription = strings.photoGalleryTitle, tint = OneSpaceSkyBlue)
                    }
                    IconButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.testTag("pick_video_button")
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = strings.videoGalleryTitle, tint = MaterialTheme.colorScheme.primary)
                    }
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(strings.typeMessageHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    FilledIconButton(
                        onClick = {
                            val txt = inputText
                            inputText = ""
                            onSendText(txt)
                        },
                        enabled = inputText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = OneSpaceSkyBlue,
                            contentColor = OneSpaceNavy
                        ),
                        modifier = Modifier.size(48.dp).testTag("send_message_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send)
                    }
                }
            }
        }
    }

    if (deleteTargetId != null) {
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text(strings.deleteMessage) },
            text = { Text(strings.messageDeletedPlaceholder) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTargetId?.let(onDeleteMessage)
                        deleteTargetId = null
                    },
                    modifier = Modifier.testTag("confirm_delete_message_button")
                ) {
                    Text(strings.deleteMessage, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetId = null }) {
                    Text(strings.back)
                }
            }
        )
    }
}
