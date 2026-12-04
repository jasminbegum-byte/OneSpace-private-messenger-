package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemePreference
import com.example.data.local.UserPreferences
import com.example.data.model.AccountStatus
import com.example.data.model.DownloadRequest
import com.example.data.model.DownloadRequestStatus
import com.example.data.model.OneSpaceConstants
import com.example.data.model.SecurityEvent
import com.example.data.model.SystemConfig
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.media.MediaCompressor
import com.example.ui.components.Base64Avatar
import com.example.ui.components.Base64Thumbnail
import com.example.ui.components.LanguageSwitcherChip
import com.example.ui.components.OneSpaceTopBar
import com.example.ui.components.ScreenSecurityEffect
import com.example.ui.components.StatusPill
import com.example.ui.theme.OneSpaceNavyDeep
import com.example.ui.theme.OneSpaceSkyBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import kotlinx.coroutines.launch

@Composable
fun UserProfileScreen(
    myProfile: UserProfile?,
    fingerprint: String,
    screenshotProtection: Boolean,
    onUpdateProfile: (displayName: String, avatarBase64: String?) -> Unit,
    onOpenPrivacy: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(myProfile?.displayName) { mutableStateOf(myProfile?.displayName.orEmpty()) }
    var newAvatarBase64 by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                MediaCompressor.compressAvatar(context, uri).onSuccess { newAvatarBase64 = it }
            }
        }
    }

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.profileTitle, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
                .widthIn(max = 560.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .testTag("profile_avatar_edit_button"),
                contentAlignment = Alignment.BottomEnd
            ) {
                Base64Avatar(
                    base64 = newAvatarBase64 ?: myProfile?.avatarBase64.orEmpty(),
                    displayName = displayName.ifBlank { "OneSpace" },
                    size = 112.dp,
                    online = true
                )
                Surface(shape = CircleShape, color = OneSpaceSkyBlue, modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = strings.selectProfilePhoto,
                            tint = OneSpaceNavyDeep,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (myProfile != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = OneSpaceSkyBlue.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = if (myProfile.parsedRole == UserRole.OWNER) strings.roleOwner else strings.roleMember,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    StatusPill(myProfile.parsedStatus)
                }
            }

            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text(strings.displayNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
            )

            Spacer(Modifier.height(14.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = OneSpaceSkyBlue)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(strings.e2eeFingerprintTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(fingerprint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onUpdateProfile(displayName.trim(), newAvatarBase64) },
                enabled = displayName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(strings.save, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenPrivacy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_privacy_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Security, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.privacySettingsTitle)
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRejected),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_sign_out_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(
    prefs: UserPreferences,
    isOwner: Boolean,
    systemConfig: SystemConfig?,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onToggleScreenshot: (Boolean) -> Unit,
    onToggleCopyBlock: (Boolean) -> Unit,
    onToggleHideNotif: (Boolean) -> Unit,
    onToggleLowBandwidth: (Boolean) -> Unit,
    onSaveGlobalOwnerPolicy: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = prefs.screenshotProtection)
    val strings = LocalStrings.current

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.privacySettingsTitle, onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.languageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        LanguageSwitcherChip(currentLanguage = prefs.language, onToggle = onLanguageChange)
                    }

                    HorizontalDivider()
                    Text(strings.darkModeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val options = listOf(
                            ThemePreference.SYSTEM to "System",
                            ThemePreference.LIGHT to "Light",
                            ThemePreference.DARK to "Dark"
                        )
                        options.forEachIndexed { idx, (pref, label) ->
                            SegmentedButton(
                                selected = prefs.themePreference == pref,
                                onClick = { onThemeChange(pref) },
                                shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                                modifier = Modifier.testTag("theme_${pref.name.lowercase()}")
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PrivacySwitchRow(
                        title = strings.screenshotProtectionTitle,
                        description = strings.screenshotProtectionDesc,
                        checked = prefs.screenshotProtection,
                        tag = "switch_screenshot_protection",
                        onCheckedChange = {
                            onToggleScreenshot(it)
                            if (isOwner) onSaveGlobalOwnerPolicy(it, prefs.hideNotificationPreviews, prefs.blockCopyPaste, prefs.lowBandwidthMode)
                        }
                    )
                    HorizontalDivider()
                    PrivacySwitchRow(
                        title = strings.blockCopyTitle,
                        description = strings.blockCopyDesc,
                        checked = prefs.blockCopyPaste,
                        tag = "switch_block_copy",
                        onCheckedChange = {
                            onToggleCopyBlock(it)
                            if (isOwner) onSaveGlobalOwnerPolicy(prefs.screenshotProtection, prefs.hideNotificationPreviews, it, prefs.lowBandwidthMode)
                        }
                    )
                    HorizontalDivider()
                    PrivacySwitchRow(
                        title = strings.hideNotifPreviewTitle,
                        description = strings.hideNotifPreviewDesc,
                        checked = prefs.hideNotificationPreviews,
                        tag = "switch_hide_notif",
                        onCheckedChange = {
                            onToggleHideNotif(it)
                            if (isOwner) onSaveGlobalOwnerPolicy(prefs.screenshotProtection, it, prefs.blockCopyPaste, prefs.lowBandwidthMode)
                        }
                    )
                    HorizontalDivider()
                    PrivacySwitchRow(
                        title = strings.lowBandwidthMode,
                        description = "WebRTC 320x240 250kbps",
                        checked = prefs.lowBandwidthMode,
                        tag = "switch_low_bandwidth",
                        onCheckedChange = {
                            onToggleLowBandwidth(it)
                            if (isOwner) onSaveGlobalOwnerPolicy(prefs.screenshotProtection, prefs.hideNotificationPreviews, prefs.blockCopyPaste, it)
                        }
                    )
                }
            }

            if (systemConfig != null && isOwner) {
                Surface(
                    color = OneSpaceSkyBlue.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.roleOwner}: Synced globally across OneSpace",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Surface(
                color = StatusPending.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = StatusPending, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(strings.privacyCaveatNote, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
fun OwnerDashboardScreen(
    allUsers: List<UserProfile>,
    downloadRequests: List<DownloadRequest>,
    securityEvents: List<SecurityEvent>,
    screenshotProtection: Boolean,
    onOpenUserReview: (String) -> Unit,
    onOpenDownloadReview: (String) -> Unit,
    onOpenPrivacy: () -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    val pendingUsers = remember(allUsers) { allUsers.filter { it.parsedStatus == AccountStatus.PENDING } }
    val approvedTotal = remember(allUsers) {
        allUsers.count { it.parsedStatus == AccountStatus.APPROVED }.coerceAtMost(OneSpaceConstants.MAX_TOTAL_ACCOUNTS)
    }
    val pendingDownloads = remember(downloadRequests) {
        downloadRequests.filter { it.parsedStatus == DownloadRequestStatus.PENDING }
    }

    Scaffold(
        topBar = {
            OneSpaceTopBar(
                title = strings.ownerDashboardTitle,
                onBack = onBack,
                actions = {
                    Button(
                        onClick = onOpenPrivacy,
                        modifier = Modifier.padding(end = 8.dp).testTag("owner_privacy_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = strings.privacySettingsTitle, modifier = Modifier.size(18.dp))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = OneSpaceSkyBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.capacityLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "$approvedTotal / ${OneSpaceConstants.MAX_TOTAL_ACCOUNTS}",
                                style = MaterialTheme.typography.titleMedium,
                                color = OneSpaceSkyBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { approvedTotal / OneSpaceConstants.MAX_TOTAL_ACCOUNTS.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }

            if (pendingUsers.isNotEmpty()) {
                item {
                    Text(
                        text = "${strings.pendingRequestsSection} (${pendingUsers.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusPending,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(pendingUsers, key = { "pending_${it.uid}" }) { user ->
                    OwnerUserRowCard(user = user, onClick = { onOpenUserReview(user.uid) })
                }
            }

            if (pendingDownloads.isNotEmpty()) {
                item {
                    Text(
                        text = "${strings.downloadRequestsSection} (${pendingDownloads.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = OneSpaceSkyBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(pendingDownloads, key = { "dl_${it.id}" }) { req ->
                    Card(
                        onClick = { onOpenDownloadReview(req.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().testTag("download_request_card_${req.id}")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Base64Avatar(base64 = req.requesterAvatarBase64, displayName = req.requesterName, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(req.requesterName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(strings.photoPermissionTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Default.Download, contentDescription = null, tint = OneSpaceSkyBlue)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "${strings.registeredUsersSection} (${allUsers.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
            items(allUsers, key = { "all_${it.uid}" }) { user ->
                OwnerUserRowCard(user = user, onClick = { onOpenUserReview(user.uid) })
            }

            item {
                Text(
                    text = strings.securityEventsSection,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
            if (securityEvents.isEmpty()) {
                item {
                    Text(strings.noDataAvailable, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(securityEvents.take(20), key = { it.id }) { event ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(event.eventType, style = MaterialTheme.typography.labelMedium, color = OneSpaceSkyBlue, fontWeight = FontWeight.Bold)
                            Text(event.details, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerUserRowCard(user: UserProfile, onClick: () -> Unit) {
    val strings = LocalStrings.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag("owner_user_card_${user.uid}")
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Base64Avatar(base64 = user.avatarBase64, displayName = user.displayName, size = 48.dp, online = user.online)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = if (user.parsedRole == UserRole.OWNER) strings.roleOwner else "•••${user.phoneLast4}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(user.parsedStatus)
        }
    }
}

@Composable
fun UserApprovalScreen(
    user: UserProfile?,
    screenshotProtection: Boolean,
    loadPrivateInfo: suspend (String) -> UserPrivateInfo?,
    onSetStatus: (String, AccountStatus) -> Unit,
    onRevokeSession: (String) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current
    var privateInfo by remember(user?.uid) { mutableStateOf<UserPrivateInfo?>(null) }

    LaunchedEffect(user?.uid) {
        if (user != null) {
            privateInfo = loadPrivateInfo(user.uid)
        }
    }

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.userApprovalTitle, onBack = onBack) }
    ) { innerPadding ->
        if (user == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(strings.noDataAvailable)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .widthIn(max = 540.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Base64Avatar(base64 = user.avatarBase64, displayName = user.displayName, size = 104.dp, online = user.online)
                Text(user.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                StatusPill(user.parsedStatus)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = OneSpaceSkyBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(privateInfo?.phoneNumber?.ifBlank { "•••${user.phoneLast4}" } ?: "•••${user.phoneLast4}")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusApproved)
                            Spacer(Modifier.width(8.dp))
                            Text(privateInfo?.email?.ifBlank { user.uid } ?: user.uid, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (user.parsedRole != UserRole.OWNER) {
                    if (user.parsedStatus == AccountStatus.PENDING || user.parsedStatus == AccountStatus.SUSPENDED) {
                        Button(
                            onClick = { onSetStatus(user.uid, AccountStatus.APPROVED) },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("approve_user_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (user.parsedStatus == AccountStatus.SUSPENDED) strings.restoreUser else strings.approve, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (user.parsedStatus == AccountStatus.PENDING) {
                        Button(
                            onClick = { onSetStatus(user.uid, AccountStatus.REJECTED) },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusRejected),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reject_user_button")
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.reject, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (user.parsedStatus == AccountStatus.APPROVED) {
                        OutlinedButton(
                            onClick = { onSetStatus(user.uid, AccountStatus.SUSPENDED) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("suspend_user_button")
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.suspendUser)
                        }
                        OutlinedButton(
                            onClick = { onRevokeSession(user.uid) },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revoke_session_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.revokeSession)
                        }
                    }
                    OutlinedButton(
                        onClick = { onSetStatus(user.uid, AccountStatus.REMOVED) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRejected),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("remove_user_button")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.removeUser)
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoDownloadPermissionScreen(
    request: DownloadRequest?,
    screenshotProtection: Boolean,
    onDecide: (requestId: String, approve: Boolean) -> Unit,
    onBack: () -> Unit
) {
    ScreenSecurityEffect(enabled = screenshotProtection)
    val strings = LocalStrings.current

    Scaffold(
        topBar = { OneSpaceTopBar(title = strings.photoPermissionTitle, onBack = onBack) }
    ) { innerPadding ->
        if (request == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text(strings.noDataAvailable)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
                    .widthIn(max = 540.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Base64Avatar(
                        base64 = request.requesterAvatarBase64,
                        displayName = request.requesterName,
                        size = 56.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(request.requesterName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(request.status, style = MaterialTheme.typography.labelMedium, color = OneSpaceSkyBlue)
                    }
                }

                Base64Thumbnail(
                    base64 = request.photoThumbnailBase64,
                    contentDescription = strings.photoPreviewTitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(18.dp))
                )

                if (request.parsedStatus == DownloadRequestStatus.PENDING) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onDecide(request.id, false)
                                onBack()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRejected),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("reject_download_button")
                        ) {
                            Text(strings.reject, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                onDecide(request.id, true)
                                onBack()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                            modifier = Modifier.weight(1f).height(50.dp).testTag("approve_download_button")
                        ) {
                            Text(strings.approve, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
