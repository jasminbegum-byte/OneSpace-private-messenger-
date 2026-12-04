package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.remote.AuthHelper
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.media.MediaCompressor
import com.example.ui.components.Base64Avatar
import com.example.ui.components.LanguageSwitcherChip
import com.example.ui.components.OfficialOneSpaceLogo
import com.example.ui.components.OneSpaceTopBar
import com.example.ui.theme.OneSpaceNavy
import com.example.ui.theme.OneSpaceNavyDeep
import com.example.ui.theme.OneSpaceSkyBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.84f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        launch { alpha.animateTo(1f, tween(500)) }
        delay(1200L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(OneSpaceNavyDeep, OneSpaceNavy, Color(0xFF0B2752))
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value)
                .padding(24.dp)
        ) {
            OfficialOneSpaceLogo(size = 180.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = LocalStrings.current.appName,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = LocalStrings.current.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = OneSpaceSkyBlue,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onGetStarted: () -> Unit
) {
    val strings = LocalStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(OneSpaceNavyDeep, OneSpaceNavy, MaterialTheme.colorScheme.background)
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LanguageSwitcherChip(currentLanguage = currentLanguage, onToggle = onLanguageChange)
            }
            Spacer(Modifier.height(12.dp))
            OfficialOneSpaceLogo(size = 156.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = strings.welcomeTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.welcomeSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.86f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            WelcomeFeatureCard(Icons.Default.Group, strings.welcomeFeatureLimit)
            Spacer(Modifier.height(12.dp))
            WelcomeFeatureCard(Icons.Default.Security, strings.welcomeFeaturePrivacy)
            Spacer(Modifier.height(12.dp))
            WelcomeFeatureCard(Icons.Default.AdminPanelSettings, strings.welcomeFeatureOwnerControl)

            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onGetStarted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("welcome_get_started_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OneSpaceSkyBlue,
                    contentColor = OneSpaceNavyDeep
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(strings.getStarted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WelcomeFeatureCard(icon: ImageVector, text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(OneSpaceSkyBlue.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = OneSpaceNavy)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun PhoneLoginScreen(
    currentUser: FirebaseUser?,
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onGoogleAuthSuccess: () -> Unit,
    onOtpSent: (fullPhone: String, verificationId: String) -> Unit,
    onContinueWithoutSms: (fullPhone: String) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isOtpLoading by remember { mutableStateOf(false) }
    var countryCode by remember { mutableStateOf("+880") }
    var phoneDigits by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var smsProviderBlocked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            AuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onGoogleAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                LanguageSwitcherChip(currentLanguage = currentLanguage, onToggle = onLanguageChange)
            }
            Spacer(Modifier.height(8.dp))
            OfficialOneSpaceLogo(size = 128.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = strings.loginTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.loginSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            // Step 1: Verified Google Identity (Credential Manager)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    if (currentUser == null) {
                        Button(
                            onClick = {
                                isGoogleLoading = true
                                errorMessage = null
                                AuthHelper.onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isGoogleLoading = false
                                        onGoogleAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isGoogleLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isGoogleLoading = false }
                                )
                            },
                            enabled = !isGoogleLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isGoogleLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.signInWithGoogle, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusApproved)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.googleVerifiedBadge,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StatusApproved,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentUser.email ?: currentUser.uid.take(12),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = countryCode,
                                onValueChange = { countryCode = it.take(5) },
                                label = { Text(strings.countryCodeLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .width(104.dp)
                                    .testTag("country_code_input")
                            )
                            OutlinedTextField(
                                value = phoneDigits,
                                onValueChange = { phoneDigits = it.filter { ch -> ch.isDigit() }.take(15) },
                                label = { Text(strings.phoneNumberLabel) },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("phone_number_input")
                            )
                        }
                        Spacer(Modifier.height(16.dp))

                        val fullPhone = "${countryCode.trim()}${phoneDigits.trim()}"
                        Button(
                            onClick = {
                                val activity = context as? Activity ?: return@Button
                                if (phoneDigits.length < 6) {
                                    errorMessage = "Enter a valid mobile number"
                                    return@Button
                                }
                                isOtpLoading = true
                                errorMessage = null
                                AuthHelper.startPhoneVerification(
                                    activity = activity,
                                    fullPhoneNumber = fullPhone,
                                    onCodeSent = { verId, _ ->
                                        isOtpLoading = false
                                        onOtpSent(fullPhone, verId)
                                    },
                                    onAutoVerified = { cred ->
                                        scope.launch {
                                            val res = AuthHelper.linkVerifiedPhoneCredential(cred)
                                            isOtpLoading = false
                                            if (res.isSuccess) {
                                                onContinueWithoutSms(fullPhone)
                                            } else {
                                                errorMessage = res.exceptionOrNull()?.localizedMessage
                                            }
                                        }
                                    },
                                    onVerificationFailed = { msg ->
                                        isOtpLoading = false
                                        errorMessage = msg
                                        smsProviderBlocked = true
                                    }
                                )
                            },
                            enabled = !isOtpLoading && phoneDigits.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("send_otp_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OneSpaceSkyBlue,
                                contentColor = OneSpaceNavyDeep
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isOtpLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Sms, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.sendOtp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (smsProviderBlocked && phoneDigits.length >= 6) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = strings.phoneProviderNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { onContinueWithoutSms(fullPhone) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("continue_verified_identity_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(strings.continueVerifiedIdentity)
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = StatusRejected.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage!!,
                        color = StatusRejected,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OtpVerificationScreen(
    phoneNumber: String,
    verificationId: String,
    onVerified: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentVerificationId by remember { mutableStateOf(verificationId) }
    var otpCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        OneSpaceTopBar(title = strings.otpTitle, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.CenterHorizontally),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OfficialOneSpaceLogo(size = 96.dp)
            Spacer(Modifier.height(16.dp))
            Text(strings.otpSubtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(phoneNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = OneSpaceSkyBlue)
            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = otpCode,
                onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text(strings.otpCodeLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("otp_code_input")
            )
            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (otpCode.length != 6) {
                        errorMessage = "Enter 6-digit OTP"
                        return@Button
                    }
                    isLoading = true
                    errorMessage = null
                    scope.launch {
                        val cred = PhoneAuthProvider.getCredential(currentVerificationId, otpCode)
                        val res = AuthHelper.linkVerifiedPhoneCredential(cred)
                        isLoading = false
                        if (res.isSuccess) onVerified()
                        else errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Invalid OTP"
                    }
                },
                enabled = !isLoading && otpCode.length == 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("verify_otp_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text(strings.verifyOtp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = {
                    val activity = context as? Activity ?: return@TextButton
                    AuthHelper.startPhoneVerification(
                        activity = activity,
                        fullPhoneNumber = phoneNumber,
                        onCodeSent = { newId, _ -> currentVerificationId = newId },
                        onAutoVerified = { cred ->
                            scope.launch {
                                if (AuthHelper.linkVerifiedPhoneCredential(cred).isSuccess) onVerified()
                            }
                        },
                        onVerificationFailed = { msg -> errorMessage = msg }
                    )
                },
                modifier = Modifier.testTag("resend_otp_button")
            ) {
                Text(strings.resendOtp)
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(errorMessage!!, color = StatusRejected, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ProfileSetupScreen(
    initialName: String,
    phoneNumber: String,
    phoneVerified: Boolean,
    isOwner: Boolean,
    onSubmit: suspend (displayName: String, phoneNumber: String, avatarBase64: String, phoneVerified: Boolean) -> Result<Unit>,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(initialName) }
    var avatarBase64 by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                MediaCompressor.compressAvatar(context, uri).onSuccess { avatarBase64 = it }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        OneSpaceTopBar(title = strings.profileSetupTitle, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.CenterHorizontally),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.profileSetupSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clickable {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("select_avatar_button"),
                contentAlignment = Alignment.BottomEnd
            ) {
                Base64Avatar(
                    base64 = avatarBase64,
                    displayName = displayName.ifBlank { "O" },
                    size = 112.dp
                )
                Surface(
                    shape = CircleShape,
                    color = OneSpaceSkyBlue,
                    modifier = Modifier.size(34.dp)
                ) {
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

            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = {
                    pickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            ) {
                Text(strings.selectProfilePhoto)
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text(strings.displayNameLabel) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_name_input")
            )

            if (isOwner) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = OneSpaceSkyBlue.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = OneSpaceNavy)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.roleOwner}: ${strings.statusApproved}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (displayName.isBlank()) {
                        errorMessage = "Display name is required"
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    scope.launch {
                        val res = onSubmit(displayName.trim(), phoneNumber, avatarBase64, phoneVerified)
                        isSubmitting = false
                        if (res.isFailure) {
                            errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Submission failed"
                        }
                    }
                },
                enabled = !isSubmitting && displayName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_profile_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                else Text(strings.submitAccessRequest, fontWeight = FontWeight.Bold)
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(errorMessage!!, color = StatusRejected, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun PendingApprovalScreen(
    displayName: String,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        OfficialOneSpaceLogo(size = 112.dp)
        Spacer(Modifier.height(20.dp))
        Surface(
            color = StatusPending.copy(alpha = 0.16f),
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = StatusPending,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = strings.pendingApprovalTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "$displayName — ${strings.pendingApprovalBody}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(48.dp)
                .testTag("pending_refresh_button")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.refreshStatus)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(48.dp)
                .testTag("pending_sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut)
        }
    }
}

@Composable
fun AccessDeniedScreen(
    reason: String,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current
    val detailText = when (reason.uppercase()) {
        "REJECTED" -> strings.accessDeniedRejected
        "SUSPENDED" -> strings.accessDeniedSuspended
        "REMOVED" -> strings.accessDeniedRemoved
        "FULL" -> strings.accessDeniedFull
        else -> reason.ifBlank { strings.accessDeniedRejected }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = StatusRejected.copy(alpha = 0.14f),
            shape = CircleShape,
            modifier = Modifier.size(84.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = StatusRejected,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = strings.accessDeniedTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = detailText,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp)
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onSignOut,
            colors = ButtonDefaults.buttonColors(containerColor = StatusRejected),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(50.dp)
                .testTag("access_denied_sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut, fontWeight = FontWeight.Bold)
        }
    }
}
