package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.R
import com.example.data.local.CachedMessageEntity
import com.example.data.local.OneSpaceDatabase
import com.example.data.local.PendingMessageEntity
import com.example.data.local.PreferencesManager
import com.example.data.model.AccountStatus
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.DeliveryStatus
import com.example.data.model.DownloadRequest
import com.example.data.model.DownloadRequestStatus
import com.example.data.model.IceCandidateRecord
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.MessageType
import com.example.data.model.OneSpaceConstants
import com.example.data.model.SecurityEvent
import com.example.data.model.SystemConfig
import com.example.data.model.UserPrivateInfo
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.media.MediaCompressor
import com.example.security.CryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.messaging
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class OneSpaceRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val preferencesManager: PreferencesManager = PreferencesManager(context.applicationContext),
    private val localDb: OneSpaceDatabase = OneSpaceDatabase.getInstance(context.applicationContext)
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isCurrentUserOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == OneSpaceConstants.OWNER_EMAIL
    }

    // --- USER & REGISTRATION FLOW ---

    fun observeMyProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSystemConfig(): Flow<SystemConfig?> = flow {
        val path = "system/config"
        emitAll(
            db.collection("system").document("config")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeApprovedMembers(currentUserId: String): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .whereArrayContains("approvedReaders", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.parsedStatus == AccountStatus.APPROVED }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsersForOwner(): Flow<List<UserProfile>> = flow {
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { if (it.parsedRole == UserRole.OWNER) 0 else 1 }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun getUserPrivateInfo(userId: String): UserPrivateInfo? {
        return try {
            db.collection("users").document(userId).collection("private").document("info")
                .get()
                .await()
                .toObject(UserPrivateInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$userId/private/info")
            null
        }
    }

    suspend fun bootstrapOwnerIfVerified(
        displayName: String,
        phoneNumber: String,
        avatarBase64: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserOwner()) return Result.failure(SecurityException("Not owner account"))
        return try {
            val (pubKey, _) = preferencesManager.getOrCreateIdentityKeys()
            val cleanPhone = phoneNumber.ifBlank { "Owner" }
            val last4 = cleanPhone.takeLast(4)
            val batch = db.batch()

            val adminRef = db.collection("admins").document(uid)
            batch.set(
                adminRef,
                mapOf(
                    "uid" to uid,
                    "email" to (auth.currentUser?.email ?: OneSpaceConstants.OWNER_EMAIL),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            val readers = existingUser.get("approvedReaders") as? List<*>
            val readerUids = readers?.filterIsInstance<String>()?.toMutableSet() ?: mutableSetOf()
            readerUids.add(uid)

            if (!existingUser.exists()) {
                batch.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName.take(60).ifBlank { "Owner" },
                        "avatarBase64" to avatarBase64.take(240000),
                        "phoneLast4" to last4,
                        "phoneVerified" to (auth.currentUser?.phoneNumber != null),
                        "role" to UserRole.OWNER.name,
                        "status" to AccountStatus.APPROVED.name,
                        "publicKeyBase64" to pubKey,
                        "approvedReaders" to readerUids.take(4),
                        "sessionEpoch" to 1L,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to displayName.take(60).ifBlank { existingUser.getString("displayName") ?: "Owner" },
                        "avatarBase64" to avatarBase64.ifBlank { existingUser.getString("avatarBase64") ?: "" }.take(240000),
                        "publicKeyBase64" to pubKey,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val configRef = db.collection("system").document("config")
            val configSnap = configRef.get().await()
            if (!configSnap.exists()) {
                batch.set(
                    configRef,
                    mapOf(
                        "maxTotalAccounts" to 4L,
                        "approvedMemberCount" to 0L,
                        "ownerUid" to uid,
                        "screenshotProtection" to true,
                        "hideNotificationPreviews" to true,
                        "blockCopyPaste" to true,
                        "defaultLowBandwidth" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val privRef = userRef.collection("private").document("info")
            val privSnap = privRef.get().await()
            val fcmToken = runCatching { Firebase.messaging.token.await() }.getOrNull().orEmpty()
            if (!privSnap.exists()) {
                batch.set(
                    privRef,
                    mapOf(
                        "uid" to uid,
                        "phoneNumber" to cleanPhone.take(30),
                        "email" to (auth.currentUser?.email ?: ""),
                        "fcmToken" to fcmToken,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    privRef,
                    mapOf(
                        "phoneNumber" to cleanPhone.take(30),
                        "fcmToken" to fcmToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun submitMemberAccessRequest(
        displayName: String,
        phoneNumber: String,
        avatarBase64: String,
        phoneVerified: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (isCurrentUserOwner()) {
            return bootstrapOwnerIfVerified(displayName, phoneNumber, avatarBase64)
        }
        return try {
            require(displayName.isNotBlank()) { "Display name required" }
            require(phoneNumber.length >= 4) { "Valid phone number required" }
            val (pubKey, _) = preferencesManager.getOrCreateIdentityKeys()
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            val fcmToken = runCatching { Firebase.messaging.token.await() }.getOrNull().orEmpty()

            if (!existing.exists()) {
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName.trim().take(60),
                        "avatarBase64" to avatarBase64.take(240000),
                        "phoneLast4" to phoneNumber.takeLast(4),
                        "phoneVerified" to phoneVerified,
                        "role" to UserRole.MEMBER.name,
                        "status" to AccountStatus.PENDING.name,
                        "publicKeyBase64" to pubKey,
                        "approvedReaders" to emptyList<String>(),
                        "sessionEpoch" to 1L,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "displayName" to displayName.trim().take(60),
                        "avatarBase64" to avatarBase64.take(240000),
                        "phoneLast4" to phoneNumber.takeLast(4),
                        "phoneVerified" to phoneVerified,
                        "publicKeyBase64" to pubKey,
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val privRef = userRef.collection("private").document("info")
            val privSnap = privRef.get().await()
            if (!privSnap.exists()) {
                privRef.set(
                    mapOf(
                        "uid" to uid,
                        "phoneNumber" to phoneNumber.take(30),
                        "email" to (auth.currentUser?.email ?: ""),
                        "fcmToken" to fcmToken,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privRef.update(
                    mapOf(
                        "phoneNumber" to phoneNumber.take(30),
                        "fcmToken" to fcmToken,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            logSecurityEvent(
                eventType = "ACCOUNT_REQUEST",
                targetUid = uid,
                details = "New access request from ${displayName.trim()}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(displayName: String, avatarBase64: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(displayName.isNotBlank())
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarBase64 != null) {
                updates["avatarBase64"] = avatarBase64.take(240000)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    // --- OWNER ADMIN OPERATIONS ---

    suspend fun ownerSetUserStatus(targetUid: String, newStatus: AccountStatus): Result<Unit> {
        val ownerUid = requireUserId()
        if (!isCurrentUserOwner()) return Result.failure(SecurityException("Owner access required"))
        return try {
            val allUsers = db.collection("users").get().await()
                .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val target = allUsers.firstOrNull { it.uid == targetUid }
                ?: error("User not found")
            if (target.parsedRole == UserRole.OWNER) {
                error("Cannot change owner status")
            }

            val currentApprovedMembers = allUsers.filter {
                it.parsedRole != UserRole.OWNER && it.parsedStatus == AccountStatus.APPROVED
            }.map { it.uid }.toMutableSet()

            if (newStatus == AccountStatus.APPROVED) {
                if (!currentApprovedMembers.contains(targetUid) &&
                    currentApprovedMembers.size >= OneSpaceConstants.MAX_APPROVED_MEMBERS
                ) {
                    error("Maximum 4 accounts reached (1 Owner + 3 Members)")
                }
                currentApprovedMembers.add(targetUid)
            } else {
                currentApprovedMembers.remove(targetUid)
            }

            val approvedReaderList = (listOf(ownerUid) + currentApprovedMembers).distinct().take(4)

            val batch = db.batch()
            // Update target status and approvedReaders
            allUsers.forEach { u ->
                val userRef = db.collection("users").document(u.uid)
                val readersForUser = if (u.uid == targetUid && newStatus != AccountStatus.APPROVED) {
                    listOf(ownerUid)
                } else {
                    approvedReaderList
                }
                if (u.uid == targetUid) {
                    batch.update(
                        userRef,
                        mapOf(
                            "status" to newStatus.name,
                            "approvedReaders" to readersForUser,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (u.parsedStatus == AccountStatus.APPROVED || u.parsedRole == UserRole.OWNER) {
                    batch.update(
                        userRef,
                        mapOf(
                            "approvedReaders" to approvedReaderList,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.update(
                db.collection("system").document("config"),
                mapOf(
                    "approvedMemberCount" to currentApprovedMembers.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val eventType = when (newStatus) {
                AccountStatus.APPROVED -> "USER_APPROVED"
                AccountStatus.REJECTED -> "USER_REJECTED"
                AccountStatus.SUSPENDED -> "USER_SUSPENDED"
                AccountStatus.REMOVED -> "USER_REMOVED"
                AccountStatus.PENDING -> "ACCOUNT_REQUEST"
            }
            logSecurityEvent(eventType, targetUid, "Owner set status of ${target.displayName} to ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun ownerRevokeUserSession(targetUid: String): Result<Unit> {
        requireUserId()
        if (!isCurrentUserOwner()) return Result.failure(SecurityException("Owner access required"))
        return try {
            db.collection("users").document(targetUid).update(
                mapOf(
                    "sessionEpoch" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logSecurityEvent("SESSION_REVOKED", targetUid, "Owner incremented session epoch for $targetUid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun ownerUpdateSystemPrivacy(
        screenshotProtection: Boolean,
        hideNotificationPreviews: Boolean,
        blockCopyPaste: Boolean,
        defaultLowBandwidth: Boolean
    ): Result<Unit> {
        requireUserId()
        if (!isCurrentUserOwner()) return Result.failure(SecurityException("Owner access required"))
        return try {
            db.collection("system").document("config").update(
                mapOf(
                    "screenshotProtection" to screenshotProtection,
                    "hideNotificationPreviews" to hideNotificationPreviews,
                    "blockCopyPaste" to blockCopyPaste,
                    "defaultLowBandwidth" to defaultLowBandwidth,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logSecurityEvent("PRIVACY_UPDATED", "", "Owner updated global OneSpace privacy policy")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "system/config")
            Result.failure(e)
        }
    }

    fun observeSecurityEvents(): Flow<List<SecurityEvent>> = flow {
        val path = "security_events"
        emitAll(
            db.collection("security_events")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SecurityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun logSecurityEvent(eventType: String, targetUid: String, details: String) {
        val uid = auth.currentUser?.uid ?: return
        val name = auth.currentUser?.displayName?.ifBlank { null } ?: "OneSpace User"
        runCatching {
            val docRef = db.collection("security_events").document()
            docRef.set(
                mapOf(
                    "actorUid" to uid,
                    "actorName" to name.take(60),
                    "eventType" to eventType.take(60),
                    "targetUid" to targetUid.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- CONVERSATIONS & REAL-TIME CHAT ---

    fun observeConversations(currentUserId: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectConversation(peer: UserProfile, myName: String): Result<String> {
        val myUid = requireUserId()
        return try {
            val participants = listOf(myUid, peer.uid).sorted()
            val convId = "dm_${participants.joinToString("_")}"
            val docRef = db.collection("conversations").document(convId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "participantUids" to participants,
                        "title" to "${myName.take(25)} • ${peer.displayName.take(25)}",
                        "groupChat" to false,
                        "lastMessagePreview" to "",
                        "lastMessageSenderId" to "",
                        "unreadCounts" to mapOf(myUid to 0L, peer.uid to 0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    // Cache encrypted ciphertext locally in Room for offline resilience
                    runCatching {
                        localDb.cachedMessageDao().upsertAll(
                            list.map {
                                CachedMessageEntity(
                                    messageId = it.id,
                                    conversationId = it.conversationId,
                                    senderId = it.senderId,
                                    senderName = it.senderName,
                                    messageType = it.messageType,
                                    ciphertext = it.ciphertext,
                                    ivBase64 = it.ivBase64,
                                    wrappedKeysJson = it.encryptedKeys[currentUserId].orEmpty(),
                                    mediaId = it.mediaId,
                                    mediaThumbBase64 = it.mediaThumbBase64,
                                    deliveryStatus = it.deliveryStatus,
                                    deletedForAll = it.deletedForAll,
                                    createdAtMs = (it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                                )
                            }
                        )
                    }
                    list
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePendingMessages(conversationId: String): Flow<List<PendingMessageEntity>> =
        localDb.pendingMessageDao().observeForConversation(conversationId)

    suspend fun queueOfflineTextMessage(
        conversationId: String,
        senderName: String,
        participantUids: List<String>,
        plaintext: String
    ): String {
        val myUid = requireUserId()
        val localId = UUID.randomUUID().toString()
        localDb.pendingMessageDao().upsert(
            PendingMessageEntity(
                localId = localId,
                conversationId = conversationId,
                senderId = myUid,
                senderName = senderName,
                participantUidsCsv = participantUids.joinToString(","),
                messageType = MessageType.TEXT.name,
                plaintext = plaintext,
                status = "QUEUED"
            )
        )
        return localId
    }

    suspend fun sendEncryptedTextMessage(
        conversationId: String,
        senderName: String,
        participantUids: List<String>,
        plaintext: String,
        localQueueId: String? = null
    ): Result<Unit> {
        val myUid = requireUserId()
        val msgId = localQueueId ?: UUID.randomUUID().toString()
        val path = "conversations/$conversationId/messages/$msgId"
        return try {
            require(plaintext.isNotBlank())
            val (_, myPrivKey) = preferencesManager.getOrCreateIdentityKeys()
            val pubKeys = mutableMapOf<String, String>()
            for (uid in participantUids) {
                val snap = db.collection("users").document(uid).get().await()
                val pub = snap.getString("publicKeyBase64").orEmpty()
                if (pub.isNotBlank()) pubKeys[uid] = pub
            }

            val envelope = CryptoManager.encryptForParticipants(
                plaintext = plaintext,
                myUid = myUid,
                myPrivateKey = myPrivKey,
                participantPublicKeys = pubKeys
            )

            val msgRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(msgId)
            val convRef = db.collection("conversations").document(conversationId)
            val convSnap = convRef.get().await()
            val existingUnread = (convSnap.get("unreadCounts") as? Map<*, *>)?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                val vn = (v as? Number)?.toLong() ?: 0L
                ks to vn
            }?.toMap()?.toMutableMap() ?: mutableMapOf()

            for (uid in participantUids) {
                if (uid != myUid) {
                    existingUnread[uid] = (existingUnread[uid] ?: 0L) + 1L
                }
            }

            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to myUid,
                    "senderName" to senderName.take(60),
                    "participantUids" to participantUids.take(4),
                    "messageType" to MessageType.TEXT.name,
                    "ciphertext" to envelope.ciphertextBase64,
                    "encryptedKeys" to envelope.wrappedKeysByUid,
                    "ivBase64" to envelope.ivBase64,
                    "deliveryStatus" to DeliveryStatus.SENT.name,
                    "deliveredTo" to listOf(myUid),
                    "readBy" to listOf(myUid),
                    "deletedForAll" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to "Encrypted message",
                    "lastMessageSenderId" to myUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts" to existingUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            if (localQueueId != null) {
                localDb.pendingMessageDao().deleteById(localQueueId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesDeliveredAndRead(conversationId: String, messages: List<ChatMessage>) {
        val myUid = auth.currentUser?.uid ?: return
        val toUpdate = messages.filter {
            it.senderId != myUid && (!it.readBy.contains(myUid) || !it.deliveredTo.contains(myUid))
        }
        if (toUpdate.isEmpty()) return
        runCatching {
            val batch = db.batch()
            toUpdate.take(20).forEach { msg ->
                val ref = db.collection("conversations").document(conversationId)
                    .collection("messages").document(msg.id)
                val delivered = (msg.deliveredTo + myUid).distinct().take(4)
                val read = (msg.readBy + myUid).distinct().take(4)
                batch.update(
                    ref,
                    mapOf(
                        "deliveredTo" to delivered,
                        "readBy" to read,
                        "deliveryStatus" to DeliveryStatus.READ.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val convRef = db.collection("conversations").document(conversationId)
            val convSnap = convRef.get().await()
            val unread = (convSnap.get("unreadCounts") as? Map<*, *>)?.mapNotNull { (k, v) ->
                val ks = k as? String ?: return@mapNotNull null
                val vn = (v as? Number)?.toLong() ?: 0L
                ks to vn
            }?.toMap()?.toMutableMap() ?: mutableMapOf()
            unread[myUid] = 0L
            batch.update(convRef, mapOf("unreadCounts" to unread, "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
        }
    }

    suspend fun deleteMessageForAll(conversationId: String, messageId: String): Result<Unit> {
        requireUserId()
        return try {
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deletedForAll" to true,
                        "ciphertext" to "",
                        "mediaThumbBase64" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    // --- MEDIA SHARING & OWNER DOWNLOAD PERMISSION ---

    fun observeMediaItems(currentUserId: String): Flow<List<MediaItem>> = flow {
        val path = "media_items"
        emitAll(
            db.collection("media_items")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MediaItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendProtectedPhoto(
        conversationId: String,
        senderName: String,
        participantUids: List<String>,
        photoUri: Uri,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val myUid = requireUserId()
        return try {
            onProgress(0.15f)
            val compressed = MediaCompressor.compressPhoto(context, photoUri).getOrThrow()
            onProgress(0.55f)
            val mediaId = UUID.randomUUID().toString()
            val senderIsOwner = isCurrentUserOwner()

            var storagePath = ""
            // Attempt Firebase Storage upload if bucket is provisioned, gracefully keeping protected Firestore payload when Storage isn't enabled
            runCatching {
                val ref = Firebase.storage.reference.child("onespace_media/$conversationId/$mediaId.jpg")
                ref.putBytes(compressed.compressedBytes).await()
                storagePath = ref.path
            }
            onProgress(0.85f)

            val mediaRef = db.collection("media_items").document(mediaId)
            val msgRef = db.collection("conversations").document(conversationId).collection("messages").document()
            val convRef = db.collection("conversations").document(conversationId)

            val batch = db.batch()
            batch.set(
                mediaRef,
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to myUid,
                    "senderName" to senderName.take(60),
                    "participantUids" to participantUids.take(4),
                    "mediaType" to MediaType.PHOTO.name,
                    "mimeType" to "image/jpeg",
                    "storagePath" to storagePath,
                    "thumbnailBase64" to compressed.thumbnailBase64.take(195000),
                    "encryptedDataBase64" to compressed.fullImageBase64.take(640000),
                    "fileSizeBytes" to compressed.compressedBytes.size.toLong(),
                    "requiresOwnerApproval" to senderIsOwner,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to myUid,
                    "senderName" to senderName.take(60),
                    "participantUids" to participantUids.take(4),
                    "messageType" to MessageType.PHOTO.name,
                    "ciphertext" to if (senderIsOwner) "Owner Protected Photo" else "Photo",
                    "mediaId" to mediaId,
                    "mediaThumbBase64" to compressed.thumbnailBase64.take(175000),
                    "deliveryStatus" to DeliveryStatus.SENT.name,
                    "deliveredTo" to listOf(myUid),
                    "readBy" to listOf(myUid),
                    "deletedForAll" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to "Shared a photo",
                    "lastMessageSenderId" to myUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            onProgress(1f)
            Result.success(mediaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "media_items")
            Result.failure(e)
        }
    }

    suspend fun sendProtectedVideo(
        conversationId: String,
        senderName: String,
        participantUids: List<String>,
        videoUri: Uri,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val myUid = requireUserId()
        return try {
            onProgress(0.1f)
            val prepared = MediaCompressor.prepareVideo(context, videoUri).getOrThrow()
            val mediaId = UUID.randomUUID().toString()
            var storagePath = ""
            // Upload video stream to Firebase Storage with live progress when Storage is provisioned
            runCatching {
                val ref = Firebase.storage.reference.child("onespace_videos/$conversationId/$mediaId.mp4")
                val task = ref.putFile(videoUri)
                task.addOnProgressListener { snap ->
                    if (snap.totalByteCount > 0) {
                        onProgress(0.2f + 0.7f * (snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()))
                    }
                }.await()
                storagePath = ref.path
            }
            if (storagePath.isBlank()) {
                // Keep local URI reference fallback if Firebase Storage bucket has not been enabled yet
                storagePath = videoUri.toString()
            }
            onProgress(0.95f)

            val mediaRef = db.collection("media_items").document(mediaId)
            val msgRef = db.collection("conversations").document(conversationId).collection("messages").document()
            val convRef = db.collection("conversations").document(conversationId)

            val batch = db.batch()
            batch.set(
                mediaRef,
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to myUid,
                    "senderName" to senderName.take(60),
                    "participantUids" to participantUids.take(4),
                    "mediaType" to MediaType.VIDEO.name,
                    "mimeType" to prepared.mimeType.take(80),
                    "storagePath" to storagePath.take(512),
                    "thumbnailBase64" to prepared.thumbnailBase64.take(195000),
                    "fileSizeBytes" to prepared.fileSizeBytes,
                    "durationMs" to prepared.durationMs,
                    "requiresOwnerApproval" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversationId,
                    "senderId" to myUid,
                    "senderName" to senderName.take(60),
                    "participantUids" to participantUids.take(4),
                    "messageType" to MessageType.VIDEO.name,
                    "ciphertext" to "Video (${prepared.durationMs / 1000}s)",
                    "mediaId" to mediaId,
                    "mediaThumbBase64" to prepared.thumbnailBase64.take(175000),
                    "deliveryStatus" to DeliveryStatus.SENT.name,
                    "deliveredTo" to listOf(myUid),
                    "readBy" to listOf(myUid),
                    "deletedForAll" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to "Shared a video",
                    "lastMessageSenderId" to myUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            onProgress(1f)
            Result.success(mediaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "media_items")
            Result.failure(e)
        }
    }

    suspend fun resolveVideoPlaybackUri(mediaItem: MediaItem): Uri? {
        if (mediaItem.storagePath.startsWith("content://") || mediaItem.storagePath.startsWith("file://")) {
            return Uri.parse(mediaItem.storagePath)
        }
        if (mediaItem.storagePath.isNotBlank()) {
            return runCatching {
                Firebase.storage.reference.child(mediaItem.storagePath).downloadUrl.await()
            }.getOrNull()
        }
        return null
    }

    fun observeDownloadRequestsForRequester(requesterId: String): Flow<List<DownloadRequest>> = flow {
        val path = "download_requests"
        emitAll(
            db.collection("download_requests")
                .whereEqualTo("requesterId", requesterId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DownloadRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == requesterId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDownloadRequestsForOwner(ownerUid: String): Flow<List<DownloadRequest>> = flow {
        val path = "download_requests"
        emitAll(
            db.collection("download_requests")
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DownloadRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun requestPhotoDownloadPermission(
        mediaItem: MediaItem,
        requester: UserProfile
    ): Result<String> {
        val myUid = requireUserId()
        return try {
            val configSnap = db.collection("system").document("config").get().await()
            val ownerUid = configSnap.getString("ownerUid")?.ifBlank { mediaItem.senderId } ?: mediaItem.senderId
            val reqId = UUID.randomUUID().toString()
            db.collection("download_requests").document(reqId).set(
                mapOf(
                    "mediaId" to mediaItem.id,
                    "conversationId" to mediaItem.conversationId,
                    "mediaOwnerId" to mediaItem.senderId,
                    "ownerUid" to ownerUid,
                    "requesterId" to myUid,
                    "requesterName" to requester.displayName.take(60),
                    "requesterAvatarBase64" to requester.avatarBase64.take(240000),
                    "photoThumbnailBase64" to mediaItem.thumbnailBase64.take(195000),
                    "status" to DownloadRequestStatus.PENDING.name,
                    "singleUseToken" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logSecurityEvent("DOWNLOAD_REQUESTED", ownerUid, "${requester.displayName} requested download for photo ${mediaItem.id}")
            Result.success(reqId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "download_requests")
            Result.failure(e)
        }
    }

    suspend fun ownerDecideDownloadRequest(
        requestId: String,
        approve: Boolean
    ): Result<Unit> {
        requireUserId()
        if (!isCurrentUserOwner()) return Result.failure(SecurityException("Owner access required"))
        return try {
            val status = if (approve) DownloadRequestStatus.APPROVED else DownloadRequestStatus.REJECTED
            val token = if (approve) UUID.randomUUID().toString() else ""
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "singleUseToken" to token,
                "decidedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (approve) {
                val expiresMs = System.currentTimeMillis() + 5 * 60 * 1000L // 5-minute short-lived single-use window
                updates["tokenExpiresAt"] = Timestamp(expiresMs / 1000L, 0)
            }
            db.collection("download_requests").document(requestId).update(updates).await()
            logSecurityEvent(
                if (approve) "DOWNLOAD_APPROVED" else "DOWNLOAD_REJECTED",
                requestId,
                "Owner ${status.name} download request $requestId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "download_requests/$requestId")
            Result.failure(e)
        }
    }

    suspend fun consumeAndSaveApprovedPhoto(
        mediaItem: MediaItem,
        request: DownloadRequest?
    ): Result<Uri> {
        val myUid = requireUserId()
        return try {
            if (mediaItem.requiresOwnerApproval && mediaItem.senderId != myUid) {
                require(request != null) { "Owner approval is required before downloading" }
                require(request.parsedStatus == DownloadRequestStatus.APPROVED) {
                    "Download is not approved (status: ${request.status})"
                }
                require(request.singleUseToken.isNotBlank()) { "Missing single-use download token" }
                // Atomically consume single-use token in Firestore BEFORE saving
                db.collection("download_requests").document(request.id).update(
                    mapOf(
                        "status" to DownloadRequestStatus.CONSUMED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logSecurityEvent("DOWNLOAD_CONSUMED", request.ownerUid, "Single-use download consumed for ${mediaItem.id}")
            }

            val bytes = when {
                mediaItem.encryptedDataBase64.isNotBlank() ->
                    Base64.decode(mediaItem.encryptedDataBase64, Base64.NO_WRAP)
                mediaItem.storagePath.isNotBlank() ->
                    Firebase.storage.reference.child(mediaItem.storagePath).getBytes(10 * 1024 * 1024L).await()
                else -> error("No image payload available")
            }
            MediaCompressor.saveApprovedPhotoToGallery(context, bytes, "OneSpace_${mediaItem.id.take(8)}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "download_requests")
            Result.failure(e)
        }
    }

    // --- WEBRTC CALL SIGNALING ---

    fun observeCalls(currentUserId: String): Flow<List<CallSession>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCall(callId: String): Flow<CallSession?> = flow {
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun createCallSession(
        callId: String,
        callerName: String,
        callee: UserProfile,
        callType: CallType,
        offerSdp: String,
        lowBandwidthMode: Boolean
    ): Result<Unit> {
        val myUid = requireUserId()
        return try {
            db.collection("calls").document(callId).set(
                mapOf(
                    "callerId" to myUid,
                    "callerName" to callerName.take(60),
                    "calleeId" to callee.uid,
                    "calleeName" to callee.displayName.take(60),
                    "participantUids" to listOf(myUid, callee.uid),
                    "callType" to callType.name,
                    "status" to CallStatus.RINGING.name,
                    "offerSdp" to offerSdp.take(39000),
                    "answerSdp" to "",
                    "lowBandwidthMode" to lowBandwidthMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallAnswer(callId: String, answerSdp: String, status: CallStatus): Result<Unit> {
        requireUserId()
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "answerSdp" to answerSdp.take(39000),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(callId: String, status: CallStatus): Result<Unit> {
        requireUserId()
        return try {
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        sdp: String
    ) {
        val myUid = auth.currentUser?.uid ?: return
        runCatching {
            db.collection("calls").document(callId).collection("ice_candidates").document().set(
                mapOf(
                    "senderId" to myUid,
                    "participantUids" to participantUids.take(2),
                    "sdpMid" to sdpMid.take(64),
                    "sdpMLineIndex" to sdpMLineIndex.toLong(),
                    "sdp" to sdp.take(4096),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeIceCandidates(callId: String, currentUserId: String): Flow<List<IceCandidateRecord>> = flow {
        val path = "calls/$callId/ice_candidates"
        emitAll(
            db.collection("calls").document(callId).collection("ice_candidates")
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError !is FirebaseFirestoreException && error is CancellationException) throw error
                    handleFirestoreError(fsError, OperationType.LIST, path)
                    throw error
                }
        )
    }
}
