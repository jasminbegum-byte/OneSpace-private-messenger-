package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole { OWNER, MEMBER }
enum class AccountStatus { PENDING, APPROVED, REJECTED, SUSPENDED, REMOVED }
enum class MessageType { TEXT, PHOTO, VIDEO, CALL_LOG }
enum class DeliveryStatus { SENT, DELIVERED, READ }
enum class MediaType { PHOTO, VIDEO }
enum class DownloadRequestStatus { PENDING, APPROVED, REJECTED, CONSUMED }
enum class CallType { AUDIO, VIDEO }
enum class CallStatus { RINGING, ACTIVE, ENDED, REJECTED, MISSED }

inline fun <reified T : Enum<T>> safeEnum(raw: String, fallback: T): T {
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    @DocumentId val id: String = "",
    val maxTotalAccounts: Long = 4L,
    val approvedMemberCount: Long = 0L,
    val ownerUid: String = "",
    val screenshotProtection: Boolean = true,
    val hideNotificationPreviews: Boolean = true,
    val blockCopyPaste: Boolean = true,
    val defaultLowBandwidth: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val avatarBase64: String = "",
    val phoneLast4: String = "",
    val phoneVerified: Boolean = false,
    val role: String = UserRole.MEMBER.name,
    val status: String = AccountStatus.PENDING.name,
    val publicKeyBase64: String = "",
    val approvedReaders: List<String> = emptyList(),
    val sessionEpoch: Long = 1L,
    val online: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = safeEnum(role, UserRole.MEMBER)
    val parsedStatus: AccountStatus get() = safeEnum(status, AccountStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val uid: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val title: String = "",
    val groupChat: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = MessageType.TEXT.name,
    val ciphertext: String = "",
    val encryptedKeys: Map<String, String> = emptyMap(),
    val ivBase64: String = "",
    val mediaId: String = "",
    val mediaThumbBase64: String = "",
    val deliveryStatus: String = DeliveryStatus.SENT.name,
    val deliveredTo: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deletedForAll: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: MessageType get() = safeEnum(messageType, MessageType.TEXT)
    val parsedStatus: DeliveryStatus get() = safeEnum(deliveryStatus, DeliveryStatus.SENT)
}

@Keep
@IgnoreExtraProperties
data class MediaItem(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantUids: List<String> = emptyList(),
    val mediaType: String = MediaType.PHOTO.name,
    val mimeType: String = "image/jpeg",
    val storagePath: String = "",
    val thumbnailBase64: String = "",
    val encryptedDataBase64: String = "",
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val requiresOwnerApproval: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMediaType: MediaType get() = safeEnum(mediaType, MediaType.PHOTO)
}

@Keep
@IgnoreExtraProperties
data class DownloadRequest(
    @DocumentId val id: String = "",
    val mediaId: String = "",
    val conversationId: String = "",
    val mediaOwnerId: String = "",
    val ownerUid: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val requesterAvatarBase64: String = "",
    val photoThumbnailBase64: String = "",
    val status: String = DownloadRequestStatus.PENDING.name,
    val singleUseToken: String = "",
    val tokenExpiresAt: Timestamp? = null,
    val decidedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: DownloadRequestStatus get() = safeEnum(status, DownloadRequestStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val offerSdp: String = "",
    val answerSdp: String = "",
    val lowBandwidthMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCallType: CallType get() = safeEnum(callType, CallType.AUDIO)
    val parsedStatus: CallStatus get() = safeEnum(status, CallStatus.RINGING)
}

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val sdp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val eventType: String = "",
    val targetUid: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object OneSpaceConstants {
    const val OWNER_EMAIL = "jasminbegum7345@gmail.com"
    const val MAX_TOTAL_ACCOUNTS = 4
    const val MAX_APPROVED_MEMBERS = 3
}
