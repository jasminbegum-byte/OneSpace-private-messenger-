package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object SplashRoute
@Serializable data object WelcomeRoute
@Serializable data object PhoneLoginRoute
@Serializable data class OtpVerificationRoute(val phoneNumber: String, val verificationId: String)
@Serializable data class ProfileSetupRoute(val phoneNumber: String, val phoneVerified: Boolean)
@Serializable data object PendingApprovalRoute
@Serializable data object MainChatsRoute
@Serializable data class IndividualChatRoute(val conversationId: String, val peerUid: String, val peerName: String)
@Serializable data class PhotoGalleryRoute(val conversationId: String = "")
@Serializable data class PhotoPreviewRoute(val mediaId: String)
@Serializable data class VideoGalleryRoute(val conversationId: String = "")
@Serializable data class VideoPlayerRoute(val mediaId: String)
@Serializable data class IncomingAudioCallRoute(val callId: String)
@Serializable data class ActiveAudioCallRoute(val callId: String)
@Serializable data class IncomingVideoCallRoute(val callId: String)
@Serializable data class ActiveVideoCallRoute(val callId: String)
@Serializable data object UserProfileRoute
@Serializable data object PrivacySettingsRoute
@Serializable data object OwnerDashboardRoute
@Serializable data class UserApprovalRoute(val userId: String)
@Serializable data class PhotoDownloadPermissionRoute(val requestId: String)
@Serializable data class AccessDeniedRoute(val reason: String)
