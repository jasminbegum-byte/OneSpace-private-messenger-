package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calling.WebRtcCallEngine
import com.example.data.local.PendingMessageEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ThemePreference
import com.example.data.local.UserPreferences
import com.example.data.model.AccountStatus
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DownloadRequest
import com.example.data.model.MediaItem
import com.example.data.model.SecurityEvent
import com.example.data.model.SystemConfig
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.remote.OneSpaceRepository
import com.example.data.remote.unwrapFirestoreError
import com.example.i18n.AppLanguage
import com.example.notifications.OneSpaceNotificationHelper
import com.example.security.CryptoManager
import com.example.sync.OfflineSyncWorker
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.webrtc.PeerConnection
import org.webrtc.SurfaceViewRenderer
import java.security.PrivateKey
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActiveCallUiState(
    val callId: String = "",
    val callType: CallType = CallType.AUDIO,
    val peerName: String = "",
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isLowBandwidth: Boolean = false,
    val connectionState: String = "CONNECTING",
    val durationSeconds: Long = 0L
)

class AppPrefsViewModel(
    private val preferencesManager: PreferencesManager
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesManager.setLanguage(language) }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesManager.setThemePreference(theme) }
    }

    fun setScreenshotProtection(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setScreenshotProtection(enabled) }
    }

    fun setBlockCopyPaste(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setBlockCopyPaste(enabled) }
    }

    fun setHideNotificationPreviews(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setHideNotificationPreviews(enabled) }
    }

    fun setLowBandwidthMode(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setLowBandwidthMode(enabled) }
    }

    fun markOnboardingSeen() {
        viewModelScope.launch { preferencesManager.setOnboardingSeen(true) }
    }
}

class OneSpaceViewModel(
    private val appContext: Context,
    private val repository: OneSpaceRepository,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String
) : ViewModel() {

    val isOwnerAccount: Boolean = repository.isCurrentUserOwner()

    private var myPrivateKey: PrivateKey? = null
    private val _identityFingerprint = MutableStateFlow("--")
    val identityFingerprint: StateFlow<String> = _identityFingerprint.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _activeCallState = MutableStateFlow(ActiveCallUiState())
    val activeCallState: StateFlow<ActiveCallUiState> = _activeCallState.asStateFlow()

    private val _sessionRevokedEvent = MutableStateFlow(false)
    val sessionRevokedEvent: StateFlow<Boolean> = _sessionRevokedEvent.asStateFlow()

    private var webRtcEngine: WebRtcCallEngine? = null
    private var iceObserverJob: Job? = null
    private var callTimerJob: Job? = null
    private val addedRemoteCandidates = mutableSetOf<String>()
    private var lastNotifiedCallId: String? = null

    val myProfile: StateFlow<UiState<UserProfile?>> = repository.observeMyProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            UiState.Success(profile)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val systemConfig: StateFlow<SystemConfig?> = repository.observeSystemConfig()
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            Log.w(TAG, "System config read warning", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val approvedMembers: StateFlow<UiState<List<UserProfile>>> = repository.observeApprovedMembers(currentUserId)
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            emit(UiState.Error(root.message ?: "Failed to load members"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allUsersForOwner: StateFlow<List<UserProfile>> =
        if (isOwnerAccount) {
            repository.observeAllUsersForOwner()
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (root !is FirebaseFirestoreException && error is CancellationException) throw error
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val conversations: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            emit(UiState.Error(root.message ?: "Failed to load conversations"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val mediaItems: StateFlow<List<MediaItem>> = repository.observeMediaItems(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myDownloadRequests: StateFlow<List<DownloadRequest>> = repository.observeDownloadRequestsForRequester(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ownerDownloadRequests: StateFlow<List<DownloadRequest>> =
        if (isOwnerAccount) {
            repository.observeDownloadRequestsForOwner(currentUserId)
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (root !is FirebaseFirestoreException && error is CancellationException) throw error
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val activeIncomingCall: StateFlow<CallSession?> = repository.observeCalls(currentUserId)
        .map { calls ->
            calls.firstOrNull {
                it.calleeId == currentUserId && it.parsedStatus == CallStatus.RINGING
            }
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            if (root !is FirebaseFirestoreException && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val securityEvents: StateFlow<List<SecurityEvent>> =
        if (isOwnerAccount) {
            repository.observeSecurityEvents()
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (root !is FirebaseFirestoreException && error is CancellationException) throw error
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    init {
        viewModelScope.launch {
            val (pub, priv) = preferencesManager.getOrCreateIdentityKeys()
            myPrivateKey = priv
            _identityFingerprint.value = CryptoManager.computeKeyFingerprint(pub)
            repository.updatePresence(true)
            OfflineSyncWorker.schedule(appContext)
        }

        // Watch sessionEpoch for Owner revocation
        viewModelScope.launch {
            combine(myProfile, preferencesManager.preferencesFlow) { profileState, prefs ->
                profileState to prefs
            }.collectLatest { (profileState, prefs) ->
                val profile = (profileState as? UiState.Success)?.data ?: return@collectLatest
                if (profile.sessionEpoch > prefs.sessionEpoch) {
                    if (prefs.sessionEpoch == 1L && profile.sessionEpoch > 1L) {
                        _sessionRevokedEvent.value = true
                    } else if (profile.sessionEpoch > prefs.sessionEpoch) {
                        _sessionRevokedEvent.value = true
                    }
                    preferencesManager.updateSessionEpoch(profile.sessionEpoch)
                }
            }
        }

        // Notify on incoming ringing calls
        viewModelScope.launch {
            combine(activeIncomingCall, preferencesManager.preferencesFlow) { call, prefs ->
                call to prefs
            }.collectLatest { (call, prefs) ->
                if (call != null && call.id != lastNotifiedCallId) {
                    lastNotifiedCallId = call.id
                    OneSpaceNotificationHelper.showNotification(
                        context = appContext,
                        channelId = OneSpaceNotificationHelper.CHANNEL_CALLS,
                        notificationId = call.id.hashCode(),
                        title = "OneSpace",
                        body = "${call.callerName} is calling (${call.callType})",
                        hideSensitivePreview = prefs.hideNotificationPreviews
                    )
                }
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearSessionRevoked() {
        _sessionRevokedEvent.value = false
    }

    suspend fun bootstrapOwner(displayName: String, phoneNumber: String, avatarBase64: String): Result<Unit> {
        return repository.bootstrapOwnerIfVerified(displayName, phoneNumber, avatarBase64)
    }

    suspend fun submitAccessRequest(
        displayName: String,
        phoneNumber: String,
        avatarBase64: String,
        phoneVerified: Boolean
    ): Result<Unit> {
        return repository.submitMemberAccessRequest(displayName, phoneNumber, avatarBase64, phoneVerified)
    }

    fun updateProfile(displayName: String, avatarBase64: String?) {
        viewModelScope.launch {
            val res = repository.updateOwnProfile(displayName, avatarBase64)
            _actionMessage.value = if (res.isSuccess) "Profile updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    suspend fun openDirectChat(peer: UserProfile): Result<String> {
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "Member"
        return repository.getOrCreateDirectConversation(peer, myName)
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        repository.observeMessages(conversationId, currentUserId)
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (root !is FirebaseFirestoreException && error is CancellationException) throw error
                emit(emptyList())
            }

    fun observePendingMessages(conversationId: String): Flow<List<PendingMessageEntity>> =
        repository.observePendingMessages(conversationId)

    fun decryptMessage(msg: ChatMessage, members: List<UserProfile>): String {
        if (msg.deletedForAll) return ""
        if (msg.ivBase64.isBlank()) return msg.ciphertext
        val senderPub = members.firstOrNull { it.uid == msg.senderId }?.publicKeyBase64
            ?: (myProfile.value as? UiState.Success)?.data?.takeIf { it.uid == msg.senderId }?.publicKeyBase64
        val wrappedKey = msg.encryptedKeys[currentUserId]
        return CryptoManager.decryptMessage(
            ciphertextBase64 = msg.ciphertext,
            ivBase64 = msg.ivBase64,
            wrappedKeyBase64 = wrappedKey,
            myPrivateKey = myPrivateKey,
            senderPublicKeyBase64 = senderPub
        ) ?: msg.ciphertext
    }

    fun sendMessage(conversationId: String, participantUids: List<String>, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "OneSpace"
        viewModelScope.launch {
            val queueId = repository.queueOfflineTextMessage(conversationId, myName, participantUids, trimmed)
            val result = repository.sendEncryptedTextMessage(
                conversationId = conversationId,
                senderName = myName,
                participantUids = participantUids,
                plaintext = trimmed,
                localQueueId = queueId
            )
            if (result.isFailure) {
                OfflineSyncWorker.schedule(appContext)
            }
        }
    }

    fun triggerOfflineSyncNow() {
        OfflineSyncWorker.schedule(appContext)
    }

    fun markConversationRead(conversationId: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repository.markMessagesDeliveredAndRead(conversationId, messages)
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            val res = repository.deleteMessageForAll(conversationId, messageId)
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun sendPhoto(conversationId: String, participantUids: List<String>, uri: Uri) {
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "OneSpace"
        viewModelScope.launch {
            _uploadProgress.value = 0.05f
            val res = repository.sendProtectedPhoto(conversationId, myName, participantUids, uri) {
                _uploadProgress.value = it
            }
            _uploadProgress.value = null
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Photo upload failed"
            }
        }
    }

    fun sendVideo(conversationId: String, participantUids: List<String>, uri: Uri) {
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "OneSpace"
        viewModelScope.launch {
            _uploadProgress.value = 0.05f
            val res = repository.sendProtectedVideo(conversationId, myName, participantUids, uri) {
                _uploadProgress.value = it
            }
            _uploadProgress.value = null
            if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Video upload failed"
            }
        }
    }

    suspend fun resolveVideoUri(item: MediaItem): Uri? = repository.resolveVideoPlaybackUri(item)

    fun requestPhotoDownload(item: MediaItem) {
        val me = (myProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.requestPhotoDownloadPermission(item, me)
            _actionMessage.value = if (res.isSuccess) {
                "Download permission requested from Owner"
            } else {
                res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun saveApprovedPhoto(item: MediaItem, request: DownloadRequest?) {
        viewModelScope.launch {
            val res = repository.consumeAndSaveApprovedPhoto(item, request)
            _actionMessage.value = if (res.isSuccess) {
                "Saved securely to Pictures/OneSpace"
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Download denied"
            }
        }
    }

    // --- OWNER ADMIN ---

    suspend fun loadUserPrivateInfo(uid: String): UserPrivateInfo? = repository.getUserPrivateInfo(uid)

    fun setUserStatus(targetUid: String, status: AccountStatus) {
        viewModelScope.launch {
            val res = repository.ownerSetUserStatus(targetUid, status)
            _actionMessage.value = if (res.isSuccess) "Updated: ${status.name}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun revokeUserSession(targetUid: String) {
        viewModelScope.launch {
            val res = repository.ownerRevokeUserSession(targetUid)
            _actionMessage.value = if (res.isSuccess) "Session revoked" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun decideDownloadRequest(requestId: String, approve: Boolean) {
        viewModelScope.launch {
            val res = repository.ownerDecideDownloadRequest(requestId, approve)
            _actionMessage.value = if (res.isSuccess) {
                if (approve) "Download approved (single-use)" else "Download rejected"
            } else {
                res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun updateSystemPrivacy(
        screenshotProtection: Boolean,
        hideNotificationPreviews: Boolean,
        blockCopyPaste: Boolean,
        defaultLowBandwidth: Boolean
    ) {
        viewModelScope.launch {
            repository.ownerUpdateSystemPrivacy(
                screenshotProtection,
                hideNotificationPreviews,
                blockCopyPaste,
                defaultLowBandwidth
            )
        }
    }

    // --- WEBRTC CALLING ---

    fun startOutgoingCall(callee: UserProfile, callType: CallType, lowBandwidth: Boolean, onCreated: (String) -> Unit) {
        val myName = (myProfile.value as? UiState.Success)?.data?.displayName ?: "OneSpace"
        val callId = UUID.randomUUID().toString()
        val participants = listOf(currentUserId, callee.uid)

        disposeCallEngine()
        val engine = createEngine(callId, participants)
        webRtcEngine = engine
        engine.initialize(enableVideo = (callType == CallType.VIDEO), lowBandwidth = lowBandwidth)

        _activeCallState.value = ActiveCallUiState(
            callId = callId,
            callType = callType,
            peerName = callee.displayName,
            isSpeakerOn = (callType == CallType.VIDEO),
            isCameraEnabled = (callType == CallType.VIDEO),
            isLowBandwidth = lowBandwidth,
            connectionState = "RINGING"
        )

        engine.createOffer(
            onOfferCreated = { offerSdp ->
                viewModelScope.launch {
                    val res = repository.createCallSession(callId, myName, callee, callType, offerSdp, lowBandwidth)
                    if (res.isSuccess) {
                        observeCallAndIce(callId)
                        onCreated(callId)
                    } else {
                        _actionMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to start call"
                        disposeCallEngine()
                    }
                }
            },
            onError = { err ->
                _actionMessage.value = err
                disposeCallEngine()
            }
        )
    }

    fun acceptIncomingCall(call: CallSession, lowBandwidth: Boolean, onAccepted: () -> Unit) {
        disposeCallEngine()
        val isVideo = call.parsedCallType == CallType.VIDEO
        val engine = createEngine(call.id, call.participantUids)
        webRtcEngine = engine
        engine.initialize(enableVideo = isVideo, lowBandwidth = lowBandwidth || call.lowBandwidthMode)

        _activeCallState.value = ActiveCallUiState(
            callId = call.id,
            callType = call.parsedCallType,
            peerName = call.callerName,
            isSpeakerOn = isVideo,
            isCameraEnabled = isVideo,
            isLowBandwidth = lowBandwidth || call.lowBandwidthMode,
            connectionState = "CONNECTING"
        )

        engine.acceptOfferAndCreateAnswer(
            offerSdp = call.offerSdp,
            enableVideo = isVideo,
            onAnswerCreated = { answerSdp ->
                viewModelScope.launch {
                    repository.updateCallAnswer(call.id, answerSdp, CallStatus.ACTIVE)
                    observeCallAndIce(call.id)
                    startCallTimer()
                    onAccepted()
                }
            },
            onError = { err ->
                _actionMessage.value = err
                disposeCallEngine()
            }
        )
    }

    fun rejectIncomingCall(callId: String) {
        viewModelScope.launch {
            repository.updateCallStatus(callId, CallStatus.REJECTED)
        }
    }

    fun endActiveCall(callId: String) {
        viewModelScope.launch {
            repository.updateCallStatus(callId, CallStatus.ENDED)
            disposeCallEngine()
        }
    }

    fun attachVideoRenderers(local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) {
        webRtcEngine?.attachRenderers(local, remote)
    }

    fun toggleMicMute() {
        val next = !_activeCallState.value.isMuted
        _activeCallState.value = _activeCallState.value.copy(isMuted = next)
        webRtcEngine?.setMicMuted(next)
    }

    fun toggleSpeaker() {
        val next = !_activeCallState.value.isSpeakerOn
        _activeCallState.value = _activeCallState.value.copy(isSpeakerOn = next)
        webRtcEngine?.setAudioRouting(next)
    }

    fun toggleCamera() {
        val next = !_activeCallState.value.isCameraEnabled
        _activeCallState.value = _activeCallState.value.copy(isCameraEnabled = next)
        webRtcEngine?.setCameraEnabled(next)
    }

    fun switchCamera() {
        webRtcEngine?.switchCamera()
    }

    fun toggleLowBandwidthCall() {
        val next = !_activeCallState.value.isLowBandwidth
        _activeCallState.value = _activeCallState.value.copy(isLowBandwidth = next)
        webRtcEngine?.setLowBandwidthMode(next)
    }

    fun observeCallSession(callId: String): Flow<CallSession?> =
        repository.observeCall(callId)
            .catch { error ->
                val root = unwrapFirestoreError(error)
                if (root !is FirebaseFirestoreException && error is CancellationException) throw error
                emit(null)
            }

    private fun createEngine(callId: String, participants: List<String>): WebRtcCallEngine {
        return WebRtcCallEngine(
            context = appContext,
            onLocalIceCandidate = { candidate ->
                viewModelScope.launch {
                    repository.addIceCandidate(
                        callId = callId,
                        participantUids = participants,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        sdp = candidate.sdp
                    )
                }
            },
            onConnectionStateChanged = { state ->
                _activeCallState.value = _activeCallState.value.copy(connectionState = state.name)
                if (state == PeerConnection.IceConnectionState.CONNECTED) {
                    startCallTimer()
                }
            },
            onRemoteVideoTrack = { }
        )
    }

    private fun observeCallAndIce(callId: String) {
        iceObserverJob?.cancel()
        addedRemoteCandidates.clear()
        iceObserverJob = viewModelScope.launch {
            launch {
                repository.observeCall(callId).collectLatest { session ->
                    if (session == null) return@collectLatest
                    if (session.answerSdp.isNotBlank() && session.callerId == currentUserId) {
                        webRtcEngine?.applyRemoteAnswer(session.answerSdp)
                        if (session.parsedStatus == CallStatus.ACTIVE) {
                            startCallTimer()
                        }
                    }
                    if (session.parsedStatus == CallStatus.ENDED ||
                        session.parsedStatus == CallStatus.REJECTED ||
                        session.parsedStatus == CallStatus.MISSED
                    ) {
                        disposeCallEngine()
                    }
                }
            }
            launch {
                repository.observeIceCandidates(callId, currentUserId).collectLatest { list ->
                    for (ice in list) {
                        if (ice.senderId != currentUserId && addedRemoteCandidates.add(ice.id)) {
                            webRtcEngine?.addRemoteIceCandidate(ice.sdpMid, ice.sdpMLineIndex.toInt(), ice.sdp)
                        }
                    }
                }
            }
        }
    }

    private fun startCallTimer() {
        if (callTimerJob?.isActive == true) return
        callTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _activeCallState.value = _activeCallState.value.copy(
                    durationSeconds = _activeCallState.value.durationSeconds + 1L
                )
            }
        }
    }

    private fun disposeCallEngine() {
        iceObserverJob?.cancel()
        iceObserverJob = null
        callTimerJob?.cancel()
        callTimerJob = null
        addedRemoteCandidates.clear()
        webRtcEngine?.dispose()
        webRtcEngine = null
    }

    override fun onCleared() {
        super.onCleared()
        disposeCallEngine()
    }

    private companion object {
        const val TAG = "OneSpaceVM"
    }
}
