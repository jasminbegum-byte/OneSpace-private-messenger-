package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.PreferencesManager
import com.example.data.local.ThemePreference
import com.example.data.model.AccountStatus
import com.example.data.model.CallType
import com.example.data.model.DownloadRequestStatus
import com.example.data.model.OneSpaceConstants
import com.example.data.model.UserProfile
import com.example.data.remote.AuthHelper
import com.example.data.remote.OneSpaceRepository
import com.example.data.remote.authStateFlow
import com.example.i18n.ProvideStrings
import com.example.notifications.OneSpaceNotificationHelper
import com.example.ui.navigation.AccessDeniedRoute
import com.example.ui.navigation.ActiveAudioCallRoute
import com.example.ui.navigation.ActiveVideoCallRoute
import com.example.ui.navigation.IncomingAudioCallRoute
import com.example.ui.navigation.IncomingVideoCallRoute
import com.example.ui.navigation.IndividualChatRoute
import com.example.ui.navigation.MainChatsRoute
import com.example.ui.navigation.OtpVerificationRoute
import com.example.ui.navigation.OwnerDashboardRoute
import com.example.ui.navigation.PendingApprovalRoute
import com.example.ui.navigation.PhoneLoginRoute
import com.example.ui.navigation.PhotoDownloadPermissionRoute
import com.example.ui.navigation.PhotoGalleryRoute
import com.example.ui.navigation.PhotoPreviewRoute
import com.example.ui.navigation.PrivacySettingsRoute
import com.example.ui.navigation.ProfileSetupRoute
import com.example.ui.navigation.SplashRoute
import com.example.ui.navigation.UserApprovalRoute
import com.example.ui.navigation.UserProfileRoute
import com.example.ui.navigation.VideoGalleryRoute
import com.example.ui.navigation.VideoPlayerRoute
import com.example.ui.navigation.WelcomeRoute
import com.example.ui.screens.AccessDeniedScreen
import com.example.ui.screens.ActiveAudioCallScreen
import com.example.ui.screens.ActiveVideoCallScreen
import com.example.ui.screens.IncomingAudioCallScreen
import com.example.ui.screens.IncomingVideoCallScreen
import com.example.ui.screens.IndividualChatScreen
import com.example.ui.screens.MainChatScreen
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.screens.PhoneLoginScreen
import com.example.ui.screens.PhotoDownloadPermissionScreen
import com.example.ui.screens.PhotoGalleryScreen
import com.example.ui.screens.PhotoPreviewScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserApprovalScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VideoGalleryScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.OneSpaceTheme
import com.example.ui.viewmodel.AppPrefsViewModel
import com.example.ui.viewmodel.OneSpaceViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        OneSpaceNotificationHelper.ensureChannels(applicationContext)

        setContent {
            val appContext = applicationContext
            val preferencesManager = remember { PreferencesManager(appContext) }
            val prefsViewModel: AppPrefsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { AppPrefsViewModel(preferencesManager) }
                }
            )
            val prefs by prefsViewModel.preferences.collectAsStateWithLifecycle()
            val darkTheme = when (prefs.themePreference) {
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            val currentUser by Firebase.auth.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

            OneSpaceTheme(darkTheme = darkTheme) {
                ProvideStrings(language = prefs.language) {
                    if (currentUser == null) {
                        UnauthenticatedFlow(
                            prefsViewModel = prefsViewModel,
                            onboardingSeen = prefs.onboardingSeen,
                            currentLanguage = prefs.language
                        )
                    } else {
                        val user = currentUser!!
                        androidx.compose.runtime.key(user.uid) {
                            AuthenticatedFlow(
                                user = user,
                                preferencesManager = preferencesManager,
                                prefsViewModel = prefsViewModel
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnauthenticatedFlow(
    prefsViewModel: AppPrefsViewModel,
    onboardingSeen: Boolean,
    currentLanguage: com.example.i18n.AppLanguage
) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = SplashRoute) {
        composable<SplashRoute> {
            SplashScreen(
                onFinished = {
                    val next = if (onboardingSeen) PhoneLoginRoute else WelcomeRoute
                    navController.navigate(next) {
                        popUpTo<SplashRoute> { inclusive = true }
                    }
                }
            )
        }
        composable<WelcomeRoute> {
            WelcomeScreen(
                currentLanguage = currentLanguage,
                onLanguageChange = prefsViewModel::setLanguage,
                onGetStarted = {
                    prefsViewModel.markOnboardingSeen()
                    navController.navigate(PhoneLoginRoute)
                }
            )
        }
        composable<PhoneLoginRoute> {
            PhoneLoginScreen(
                currentUser = null,
                currentLanguage = currentLanguage,
                onLanguageChange = prefsViewModel::setLanguage,
                onGoogleAuthSuccess = {},
                onOtpSent = { _, _ -> },
                onContinueWithoutSms = {}
            )
        }
    }
}

@Composable
private fun AuthenticatedFlow(
    user: FirebaseUser,
    preferencesManager: PreferencesManager,
    prefsViewModel: AppPrefsViewModel
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OneSpaceViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                OneSpaceViewModel(
                    appContext = appContext,
                    repository = OneSpaceRepository(appContext, db, Firebase.auth, preferencesManager),
                    preferencesManager = preferencesManager,
                    currentUserId = user.uid
                )
            }
        }
    )

    val prefs by prefsViewModel.preferences.collectAsStateWithLifecycle()
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val systemConfig by viewModel.systemConfig.collectAsStateWithLifecycle()
    val membersState by viewModel.approvedMembers.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val mediaItems by viewModel.mediaItems.collectAsStateWithLifecycle()
    val myDownloadRequests by viewModel.myDownloadRequests.collectAsStateWithLifecycle()
    val allUsersForOwner by viewModel.allUsersForOwner.collectAsStateWithLifecycle()
    val ownerDownloadRequests by viewModel.ownerDownloadRequests.collectAsStateWithLifecycle()
    val securityEvents by viewModel.securityEvents.collectAsStateWithLifecycle()
    val activeIncomingCall by viewModel.activeIncomingCall.collectAsStateWithLifecycle()
    val activeCallState by viewModel.activeCallState.collectAsStateWithLifecycle()
    val sessionRevoked by viewModel.sessionRevokedEvent.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val fingerprint by viewModel.identityFingerprint.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()

    var pendingCallGrantAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (audioOk) {
            pendingCallGrantAction?.invoke()
        } else {
            scope.launch { snackbarHostState.showSnackbar("Microphone permission is required for calls") }
        }
        pendingCallGrantAction = null
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearActionMessage()
    }

    LaunchedEffect(sessionRevoked) {
        if (sessionRevoked) {
            viewModel.clearSessionRevoked()
            AuthHelper.signOut(credentialManager, scope)
        }
    }

    LaunchedEffect(systemConfig) {
        val cfg = systemConfig ?: return@LaunchedEffect
        if (!viewModel.isOwnerAccount) {
            prefsViewModel.setScreenshotProtection(cfg.screenshotProtection)
            prefsViewModel.setBlockCopyPaste(cfg.blockCopyPaste)
            prefsViewModel.setHideNotificationPreviews(cfg.hideNotificationPreviews)
            prefsViewModel.setLowBandwidthMode(cfg.defaultLowBandwidth)
        }
    }

    fun launchWithCallPermissions(needsCamera: Boolean, action: () -> Unit) {
        val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (needsCamera) required.add(Manifest.permission.CAMERA)
        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            action()
        } else {
            pendingCallGrantAction = action
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val performSignOut: () -> Unit = {
        AuthHelper.signOut(credentialManager, scope)
    }

    val myProfile = (profileState as? UiState.Success)?.data
    LaunchedEffect(profileState, currentRoute) {
        if (profileState is UiState.Success) {
            when {
                myProfile == null -> {
                    val isPreProfileRoute = currentRoute.contains("PhoneLoginRoute") ||
                        currentRoute.contains("OtpVerificationRoute") ||
                        currentRoute.contains("ProfileSetupRoute")
                    if (!isPreProfileRoute) {
                        navController.navigate(PhoneLoginRoute) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                myProfile.parsedStatus == AccountStatus.PENDING -> {
                    if (!currentRoute.contains("PendingApprovalRoute")) {
                        navController.navigate(PendingApprovalRoute) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                myProfile.parsedStatus == AccountStatus.REJECTED ||
                    myProfile.parsedStatus == AccountStatus.SUSPENDED ||
                    myProfile.parsedStatus == AccountStatus.REMOVED -> {
                    if (!currentRoute.contains("AccessDeniedRoute")) {
                        navController.navigate(AccessDeniedRoute(myProfile.status)) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
                myProfile.parsedStatus == AccountStatus.APPROVED -> {
                    val isAuthRoute = currentRoute.isBlank() ||
                        currentRoute.contains("PhoneLoginRoute") ||
                        currentRoute.contains("OtpVerificationRoute") ||
                        currentRoute.contains("ProfileSetupRoute") ||
                        currentRoute.contains("PendingApprovalRoute") ||
                        currentRoute.contains("AccessDeniedRoute")
                    if (isAuthRoute) {
                        navController.navigate(MainChatsRoute) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(activeIncomingCall?.id, myProfile?.status) {
        val call = activeIncomingCall ?: return@LaunchedEffect
        if (myProfile?.parsedStatus == AccountStatus.APPROVED &&
            !currentRoute.contains("CallRoute")
        ) {
            val route = if (call.parsedCallType == CallType.VIDEO) {
                IncomingVideoCallRoute(call.id)
            } else {
                IncomingAudioCallRoute(call.id)
            }
            navController.navigate(route)
        }
    }

    if (profileState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val startCallWithMember: (UserProfile, CallType) -> Unit = { peer, callType ->
        launchWithCallPermissions(needsCamera = (callType == CallType.VIDEO)) {
            viewModel.startOutgoingCall(peer, callType, prefs.lowBandwidthMode) { callId ->
                if (callType == CallType.VIDEO) {
                    navController.navigate(ActiveVideoCallRoute(callId))
                } else {
                    navController.navigate(ActiveAudioCallRoute(callId))
                }
            }
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { outerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
            NavHost(navController = navController, startDestination = PhoneLoginRoute) {
                composable<PhoneLoginRoute> {
                    PhoneLoginScreen(
                        currentUser = user,
                        currentLanguage = prefs.language,
                        onLanguageChange = prefsViewModel::setLanguage,
                        onGoogleAuthSuccess = {},
                        onOtpSent = { fullPhone, verId ->
                            navController.navigate(OtpVerificationRoute(fullPhone, verId))
                        },
                        onContinueWithoutSms = { fullPhone ->
                            navController.navigate(ProfileSetupRoute(fullPhone, phoneVerified = false))
                        }
                    )
                }

                composable<OtpVerificationRoute> { entry ->
                    val args = entry.toRoute<OtpVerificationRoute>()
                    OtpVerificationScreen(
                        phoneNumber = args.phoneNumber,
                        verificationId = args.verificationId,
                        onVerified = {
                            navController.navigate(ProfileSetupRoute(args.phoneNumber, phoneVerified = true))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<ProfileSetupRoute> { entry ->
                    val args = entry.toRoute<ProfileSetupRoute>()
                    ProfileSetupScreen(
                        initialName = user.displayName.orEmpty(),
                        phoneNumber = args.phoneNumber,
                        phoneVerified = args.phoneVerified,
                        isOwner = viewModel.isOwnerAccount,
                        onSubmit = { displayName, phone, avatarB64, phoneVerified ->
                            val approvedCount = systemConfig?.approvedMemberCount ?: 0L
                            if (!viewModel.isOwnerAccount && approvedCount >= OneSpaceConstants.MAX_APPROVED_MEMBERS) {
                                navController.navigate(AccessDeniedRoute("FULL"))
                                Result.failure(IllegalStateException("Space capacity reached"))
                            } else if (viewModel.isOwnerAccount) {
                                viewModel.bootstrapOwner(displayName, phone, avatarB64)
                            } else {
                                viewModel.submitAccessRequest(displayName, phone, avatarB64, phoneVerified)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PendingApprovalRoute> {
                    PendingApprovalScreen(
                        displayName = myProfile?.displayName ?: user.displayName.orEmpty(),
                        onRefresh = { viewModel.triggerOfflineSyncNow() },
                        onSignOut = performSignOut
                    )
                }

                composable<AccessDeniedRoute> { entry ->
                    val args = entry.toRoute<AccessDeniedRoute>()
                    AccessDeniedScreen(reason = args.reason, onSignOut = performSignOut)
                }

                composable<MainChatsRoute> {
                    val pendingUsers = allUsersForOwner.count { it.parsedStatus == AccountStatus.PENDING }
                    val pendingDl = ownerDownloadRequests.count { it.parsedStatus == DownloadRequestStatus.PENDING }
                    MainChatScreen(
                        currentUserId = user.uid,
                        isOwner = viewModel.isOwnerAccount,
                        myProfile = myProfile,
                        membersState = membersState,
                        conversationsState = conversationsState,
                        pendingApprovalCount = pendingUsers,
                        pendingDownloadCount = pendingDl,
                        screenshotProtection = prefs.screenshotProtection,
                        onOpenConversation = { convId, peerUid, peerName ->
                            navController.navigate(IndividualChatRoute(convId, peerUid, peerName))
                        },
                        onStartChatWithMember = { peer -> viewModel.openDirectChat(peer) },
                        onStartAudioCall = { peer -> startCallWithMember(peer, CallType.AUDIO) },
                        onStartVideoCall = { peer -> startCallWithMember(peer, CallType.VIDEO) },
                        onOpenPhotoGallery = { navController.navigate(PhotoGalleryRoute("")) },
                        onOpenVideoGallery = { navController.navigate(VideoGalleryRoute("")) },
                        onOpenProfile = { navController.navigate(UserProfileRoute) },
                        onOpenPrivacy = { navController.navigate(PrivacySettingsRoute) },
                        onOpenOwnerDashboard = { navController.navigate(OwnerDashboardRoute) }
                    )
                }

                composable<IndividualChatRoute> { entry ->
                    val args = entry.toRoute<IndividualChatRoute>()
                    val members = (membersState as? UiState.Success)?.data.orEmpty()
                    val peerProfile = members.firstOrNull { it.uid == args.peerUid }
                    val participants = remember(args.peerUid, user.uid) {
                        listOf(user.uid, args.peerUid).filter { it.isNotBlank() }.distinct()
                    }
                    val messages by viewModel.observeMessages(args.conversationId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val pendingMessages by viewModel.observePendingMessages(args.conversationId)
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    IndividualChatScreen(
                        conversationId = args.conversationId,
                        peerUid = args.peerUid,
                        peerName = args.peerName,
                        currentUserId = user.uid,
                        peerProfile = peerProfile,
                        members = members,
                        messages = messages,
                        pendingMessages = pendingMessages,
                        uploadProgress = uploadProgress,
                        screenshotProtection = prefs.screenshotProtection,
                        blockCopyPaste = prefs.blockCopyPaste,
                        decryptMessage = { msg -> viewModel.decryptMessage(msg, members) },
                        onMarkRead = { list -> viewModel.markConversationRead(args.conversationId, list) },
                        onSendText = { txt -> viewModel.sendMessage(args.conversationId, participants, txt) },
                        onRetrySync = { viewModel.triggerOfflineSyncNow() },
                        onSendPhoto = { uri -> viewModel.sendPhoto(args.conversationId, participants, uri) },
                        onSendVideo = { uri -> viewModel.sendVideo(args.conversationId, participants, uri) },
                        onDeleteMessage = { msgId -> viewModel.deleteMessage(args.conversationId, msgId) },
                        onOpenPhotoPreview = { mediaId -> navController.navigate(PhotoPreviewRoute(mediaId)) },
                        onOpenVideoPlayer = { mediaId -> navController.navigate(VideoPlayerRoute(mediaId)) },
                        onStartAudioCall = { peerProfile?.let { startCallWithMember(it, CallType.AUDIO) } },
                        onStartVideoCall = { peerProfile?.let { startCallWithMember(it, CallType.VIDEO) } },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PhotoGalleryRoute> { entry ->
                    val args = entry.toRoute<PhotoGalleryRoute>()
                    PhotoGalleryScreen(
                        mediaItems = mediaItems,
                        conversationId = args.conversationId,
                        screenshotProtection = prefs.screenshotProtection,
                        onOpenPhoto = { id -> navController.navigate(PhotoPreviewRoute(id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PhotoPreviewRoute> { entry ->
                    val args = entry.toRoute<PhotoPreviewRoute>()
                    val item = mediaItems.firstOrNull { it.id == args.mediaId }
                    val req = myDownloadRequests.firstOrNull { it.mediaId == args.mediaId }
                    PhotoPreviewScreen(
                        mediaItem = item,
                        currentUserId = user.uid,
                        isOwner = viewModel.isOwnerAccount,
                        latestDownloadRequest = req,
                        screenshotProtection = prefs.screenshotProtection,
                        onRequestDownload = viewModel::requestPhotoDownload,
                        onDownloadApproved = viewModel::saveApprovedPhoto,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<VideoGalleryRoute> { entry ->
                    val args = entry.toRoute<VideoGalleryRoute>()
                    VideoGalleryScreen(
                        mediaItems = mediaItems,
                        conversationId = args.conversationId,
                        screenshotProtection = prefs.screenshotProtection,
                        onOpenVideo = { id -> navController.navigate(VideoPlayerRoute(id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<VideoPlayerRoute> { entry ->
                    val args = entry.toRoute<VideoPlayerRoute>()
                    val item = mediaItems.firstOrNull { it.id == args.mediaId }
                    VideoPlayerScreen(
                        mediaItem = item,
                        screenshotProtection = prefs.screenshotProtection,
                        resolveUri = viewModel::resolveVideoUri,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<IncomingAudioCallRoute> { entry ->
                    val args = entry.toRoute<IncomingAudioCallRoute>()
                    val call by viewModel.observeCallSession(args.callId)
                        .collectAsStateWithLifecycle(initialValue = activeIncomingCall)
                    IncomingAudioCallScreen(
                        call = call,
                        screenshotProtection = prefs.screenshotProtection,
                        onAccept = { session ->
                            launchWithCallPermissions(needsCamera = false) {
                                viewModel.acceptIncomingCall(session, prefs.lowBandwidthMode) {
                                    navController.navigate(ActiveAudioCallRoute(session.id)) {
                                        popUpTo<IncomingAudioCallRoute> { inclusive = true }
                                    }
                                }
                            }
                        },
                        onReject = viewModel::rejectIncomingCall,
                        onDismiss = { navController.popBackStack() }
                    )
                }

                composable<ActiveAudioCallRoute> { entry ->
                    val args = entry.toRoute<ActiveAudioCallRoute>()
                    val call by viewModel.observeCallSession(args.callId).collectAsStateWithLifecycle(initialValue = null)
                    ActiveAudioCallScreen(
                        callId = args.callId,
                        callSession = call,
                        callUiState = activeCallState,
                        screenshotProtection = prefs.screenshotProtection,
                        onToggleMute = viewModel::toggleMicMute,
                        onToggleSpeaker = viewModel::toggleSpeaker,
                        onEndCall = viewModel::endActiveCall,
                        onCallEnded = { navController.popBackStack() }
                    )
                }

                composable<IncomingVideoCallRoute> { entry ->
                    val args = entry.toRoute<IncomingVideoCallRoute>()
                    val call by viewModel.observeCallSession(args.callId)
                        .collectAsStateWithLifecycle(initialValue = activeIncomingCall)
                    IncomingVideoCallScreen(
                        call = call,
                        screenshotProtection = prefs.screenshotProtection,
                        onAccept = { session ->
                            launchWithCallPermissions(needsCamera = true) {
                                viewModel.acceptIncomingCall(session, prefs.lowBandwidthMode) {
                                    navController.navigate(ActiveVideoCallRoute(session.id)) {
                                        popUpTo<IncomingVideoCallRoute> { inclusive = true }
                                    }
                                }
                            }
                        },
                        onReject = viewModel::rejectIncomingCall,
                        onDismiss = { navController.popBackStack() }
                    )
                }

                composable<ActiveVideoCallRoute> { entry ->
                    val args = entry.toRoute<ActiveVideoCallRoute>()
                    val call by viewModel.observeCallSession(args.callId).collectAsStateWithLifecycle(initialValue = null)
                    ActiveVideoCallScreen(
                        callId = args.callId,
                        callSession = call,
                        callUiState = activeCallState,
                        screenshotProtection = prefs.screenshotProtection,
                        attachRenderers = viewModel::attachVideoRenderers,
                        onToggleMute = viewModel::toggleMicMute,
                        onToggleSpeaker = viewModel::toggleSpeaker,
                        onToggleCamera = viewModel::toggleCamera,
                        onSwitchCamera = viewModel::switchCamera,
                        onToggleLowBandwidth = viewModel::toggleLowBandwidthCall,
                        onEndCall = viewModel::endActiveCall,
                        onCallEnded = { navController.popBackStack() }
                    )
                }

                composable<UserProfileRoute> {
                    UserProfileScreen(
                        myProfile = myProfile,
                        fingerprint = fingerprint,
                        screenshotProtection = prefs.screenshotProtection,
                        onUpdateProfile = viewModel::updateProfile,
                        onOpenPrivacy = { navController.navigate(PrivacySettingsRoute) },
                        onSignOut = performSignOut,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PrivacySettingsRoute> {
                    PrivacySettingsScreen(
                        prefs = prefs,
                        isOwner = viewModel.isOwnerAccount,
                        systemConfig = systemConfig,
                        onLanguageChange = prefsViewModel::setLanguage,
                        onThemeChange = prefsViewModel::setTheme,
                        onToggleScreenshot = prefsViewModel::setScreenshotProtection,
                        onToggleCopyBlock = prefsViewModel::setBlockCopyPaste,
                        onToggleHideNotif = prefsViewModel::setHideNotificationPreviews,
                        onToggleLowBandwidth = prefsViewModel::setLowBandwidthMode,
                        onSaveGlobalOwnerPolicy = viewModel::updateSystemPrivacy,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<OwnerDashboardRoute> {
                    OwnerDashboardScreen(
                        allUsers = allUsersForOwner,
                        downloadRequests = ownerDownloadRequests,
                        securityEvents = securityEvents,
                        screenshotProtection = prefs.screenshotProtection,
                        onOpenUserReview = { uid -> navController.navigate(UserApprovalRoute(uid)) },
                        onOpenDownloadReview = { reqId -> navController.navigate(PhotoDownloadPermissionRoute(reqId)) },
                        onOpenPrivacy = { navController.navigate(PrivacySettingsRoute) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<UserApprovalRoute> { entry ->
                    val args = entry.toRoute<UserApprovalRoute>()
                    val targetUser = allUsersForOwner.firstOrNull { it.uid == args.userId }
                    UserApprovalScreen(
                        user = targetUser,
                        screenshotProtection = prefs.screenshotProtection,
                        loadPrivateInfo = viewModel::loadUserPrivateInfo,
                        onSetStatus = viewModel::setUserStatus,
                        onRevokeSession = viewModel::revokeUserSession,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PhotoDownloadPermissionRoute> { entry ->
                    val args = entry.toRoute<PhotoDownloadPermissionRoute>()
                    val req = ownerDownloadRequests.firstOrNull { it.id == args.requestId }
                    PhotoDownloadPermissionScreen(
                        request = req,
                        screenshotProtection = prefs.screenshotProtection,
                        onDecide = viewModel::decideDownloadRequest,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
