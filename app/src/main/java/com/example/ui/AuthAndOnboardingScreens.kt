package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.cloud.CloudMember
import com.example.data.cloud.CloudMembershipEntry
import com.example.data.cloud.CloudPendingRequestRef
import com.example.data.cloud.EmailSignUpOutcome
import com.example.data.cloud.GoogleAuthHelper
import com.example.domain.DefaultSchoolTemplate
import com.example.domain.EmailAuthMode
import com.example.domain.LegalConfig
import com.example.domain.OrgRole
import com.example.domain.SyncStatus
import com.example.ui.designsystem.AdaptiveTitleText
import com.example.ui.designsystem.GlassBackdropCanvas
import com.example.ui.designsystem.GlassButton
import com.example.ui.designsystem.GlassButtonVariant
import com.example.ui.designsystem.GlassCard
import com.example.ui.designsystem.GlassChip
import com.example.ui.designsystem.GlassIntensity
import com.example.ui.designsystem.GlassScrollableTabStrip
import com.example.ui.designsystem.GlassSurface
import com.example.ui.designsystem.GlassTextField
import com.example.ui.designsystem.LoadingState
import com.example.ui.theme.AbsentAmber
import com.example.ui.theme.AbsentAmberContainer
import com.example.ui.theme.AppTheme
import com.example.ui.theme.FailRed
import com.example.ui.theme.FailRedContainer
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PassGreen
import com.example.ui.theme.PassGreenContainer
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.calmEnterOnce
import com.example.util.ImageUtils
import com.google.firebase.auth.AuthCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LegalDocType(val title: String) {
    PRIVACY_POLICY("Privacy Policy"),
    TERMS_OF_SERVICE("Terms of Service"),
    SUPPORT("Support & Help"),
    DELETE_ACCOUNT("Delete Account & Data")
}

// =============================================================================
// 1. LOGIN / SIGN-UP FIRST SCREEN (Google Sign-In + E-mail & Password)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    isOnline: Boolean = true,
    onOpenLegalDoc: (LegalDocType) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val colors = AppTheme.colors
    val radii = AppTheme.radii

    var isCheckingAutoSignIn by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf("Signing in…") }
    var authError by remember { mutableStateOf<String?>(null) }
    var authInfo by remember { mutableStateOf<String?>(null) }

    var emailMode by remember { mutableStateOf(EmailAuthMode.SIGN_IN) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    // Same-email collision & linking state (never creates a second account)
    var pendingGoogleCredToLink by remember { mutableStateOf<AuthCredential?>(null) }
    var signUpCollisionEmail by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        GoogleAuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { isCheckingAutoSignIn = false },
            onUnauthenticated = { isCheckingAutoSignIn = false }
        )
    }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Branded Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .calmEnterOnce(index = 0)
                            .clip(RoundedCornerShape(radii.xl))
                            .background(
                                Brush.linearGradient(listOf(NavyDark, NavyPrimary, SteelSecondary))
                            )
                            .padding(horizontal = 24.dp, vertical = 22.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = "School Report Card",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "School Report Card",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Multi-School Report Cards, Marks & Staff Collaboration",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Sign-In / Sign-Up Card (BOTH Google & E-mail/Password)
                    GlassCard(
                        intensity = GlassIntensity.Prominent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .calmEnterOnce(index = 1)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = colors.primaryAccent
                                )
                                AdaptiveTitleText(
                                    text = "Sign in or create account",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.primaryAccent
                                )
                            }

                            if (!isOnline) {
                                OfflineActionNoticeBanner(
                                    message = "Internet connection required for first-time sign-in. Once signed in, the app works fully offline."
                                )
                            }

                            if (authError != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = FailRedContainer,
                                    border = BorderStroke(1.dp, FailRed.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_error_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = FailRed)
                                        Text(
                                            text = authError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FailRed
                                        )
                                    }
                                }
                            }

                            if (authInfo != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PassGreenContainer,
                                    border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_info_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen)
                                        Text(
                                            text = authInfo.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PassGreen
                                        )
                                    }
                                }
                            }

                            // Guided linking banner if Google Sign-In collided with an existing password account
                            if (pendingGoogleCredToLink != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = AbsentAmberContainer,
                                    border = BorderStroke(1.dp, AbsentAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Link, contentDescription = null, tint = AbsentAmber)
                                        Text(
                                            text = "Link Google Account: Enter your existing password below once to sign in and link Google to the exact same account (single set of memberships).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }

                            if (isCheckingAutoSignIn || isBusy) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (isCheckingAutoSignIn) "Checking active session…" else busyLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            } else {
                                // 1) Continue with Google
                                GlassButton(
                                    text = "Continue with Google",
                                    onClick = {
                                        authError = null
                                        authInfo = null
                                        signUpCollisionEmail = null
                                        busyLabel = "Signing in with Google…"
                                        isBusy = true
                                        GoogleAuthHelper.onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isBusy = false
                                                pendingGoogleCredToLink = null
                                            },
                                            onCollisionNeedsPasswordLink = { cred, emailHint, msg ->
                                                isBusy = false
                                                pendingGoogleCredToLink = cred
                                                if (emailHint.isNotBlank()) email = emailHint
                                                emailMode = EmailAuthMode.SIGN_IN
                                                authError = msg
                                            },
                                            onAuthError = { msg ->
                                                isBusy = false
                                                authError = msg
                                            },
                                            onAuthCancelled = { isBusy = false }
                                        )
                                    },
                                    enabled = isOnline,
                                    leadingIcon = Icons.Default.VerifiedUser,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("google_sign_in_button")
                                )

                                // Divider between Google and E-mail/Password
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.solidBorder)
                                    Text(
                                        text = "OR USE E-MAIL",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textSecondary
                                    )
                                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.solidBorder)
                                }

                                // 2) E-mail & Password Mode Selector (Sign In / Sign Up)
                                if (emailMode != EmailAuthMode.FORGOT_PASSWORD) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(EmailAuthMode.SIGN_IN, EmailAuthMode.SIGN_UP).forEach { tab ->
                                            GlassChip(
                                                label = tab.label,
                                                selected = emailMode == tab,
                                                onClick = {
                                                    emailMode = tab
                                                    authError = null
                                                    authInfo = null
                                                    signUpCollisionEmail = null
                                                },
                                                modifier = Modifier.testTag("auth_tab_${tab.name.lowercase()}")
                                            )
                                        }
                                    }
                                } else {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Reset Password",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.primaryAccent,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                        GlassButton(
                                            text = "Back to Sign In",
                                            onClick = {
                                                emailMode = EmailAuthMode.SIGN_IN
                                                authError = null
                                                authInfo = null
                                            },
                                            variant = GlassButtonVariant.Text,
                                            modifier = Modifier.testTag("auth_back_to_sign_in")
                                        )
                                    }
                                }

                                // Sign-Up Full Name field
                                if (emailMode == EmailAuthMode.SIGN_UP) {
                                    GlassTextField(
                                        value = fullName,
                                        onValueChange = { fullName = it },
                                        label = "Full Name",
                                        leadingIcon = Icons.Default.Person,
                                        singleLine = true,
                                        modifier = Modifier.testTag("auth_name_input")
                                    )
                                }

                                // E-mail field (all 3 modes)
                                GlassTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        if (signUpCollisionEmail != null) signUpCollisionEmail = null
                                    },
                                    label = "E-mail Address",
                                    leadingIcon = Icons.Default.Email,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    singleLine = true,
                                    modifier = Modifier.testTag("auth_email_input")
                                )

                                // Password field (Sign In & Sign Up)
                                if (emailMode != EmailAuthMode.FORGOT_PASSWORD) {
                                    GlassTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = if (emailMode == EmailAuthMode.SIGN_UP) "Password (min. 6 characters)" else "Password",
                                        leadingIcon = Icons.Default.Lock,
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showPassword = !showPassword },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Icon(
                                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                                )
                                            }
                                        },
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        modifier = Modifier.testTag("auth_password_input")
                                    )
                                }

                                // Confirm Password field (Sign Up)
                                if (emailMode == EmailAuthMode.SIGN_UP) {
                                    GlassTextField(
                                        value = confirmPassword,
                                        onValueChange = { confirmPassword = it },
                                        label = "Confirm Password",
                                        leadingIcon = Icons.Default.Lock,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        singleLine = true,
                                        modifier = Modifier.testTag("auth_confirm_password_input")
                                    )
                                }

                                // Forgot password link (Sign In mode)
                                if (emailMode == EmailAuthMode.SIGN_IN) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        GlassButton(
                                            text = "Forgot password?",
                                            onClick = {
                                                emailMode = EmailAuthMode.FORGOT_PASSWORD
                                                authError = null
                                                authInfo = null
                                            },
                                            variant = GlassButtonVariant.Text,
                                            modifier = Modifier.testTag("forgot_password_button")
                                        )
                                    }
                                }

                                // Primary E-mail Action Button
                                GlassButton(
                                    text = when (emailMode) {
                                        EmailAuthMode.SIGN_IN -> if (pendingGoogleCredToLink != null) {
                                            "Sign In & Link Google Account"
                                        } else {
                                            "Sign In with E-mail"
                                        }
                                        EmailAuthMode.SIGN_UP -> "Sign Up with E-mail"
                                        EmailAuthMode.FORGOT_PASSWORD -> "Send Reset Link"
                                    },
                                    onClick = {
                                        authError = null
                                        authInfo = null
                                        when (emailMode) {
                                            EmailAuthMode.SIGN_IN -> {
                                                busyLabel = if (pendingGoogleCredToLink != null) {
                                                    "Signing in & linking Google…"
                                                } else {
                                                    "Signing in…"
                                                }
                                                isBusy = true
                                                GoogleAuthHelper.signInWithEmailPassword(
                                                    context = context,
                                                    email = email,
                                                    password = password,
                                                    pendingGoogleCredentialToLink = pendingGoogleCredToLink,
                                                    scope = scope,
                                                    onSuccess = {
                                                        isBusy = false
                                                        pendingGoogleCredToLink = null
                                                    },
                                                    onError = { msg ->
                                                        isBusy = false
                                                        authError = msg
                                                    }
                                                )
                                            }

                                            EmailAuthMode.SIGN_UP -> {
                                                busyLabel = "Creating account & sending verification…"
                                                isBusy = true
                                                GoogleAuthHelper.signUpWithEmailPassword(
                                                    context = context,
                                                    fullName = fullName,
                                                    email = email,
                                                    password = password,
                                                    confirmPassword = confirmPassword,
                                                    scope = scope
                                                ) { outcome ->
                                                    isBusy = false
                                                    when (outcome) {
                                                        EmailSignUpOutcome.VerificationSent -> {
                                                            signUpCollisionEmail = null
                                                        }
                                                        is EmailSignUpOutcome.EmailAlreadyExists -> {
                                                            signUpCollisionEmail = outcome.email
                                                            authError = outcome.message
                                                        }
                                                        is EmailSignUpOutcome.Error -> {
                                                            authError = outcome.message
                                                        }
                                                    }
                                                }
                                            }

                                            EmailAuthMode.FORGOT_PASSWORD -> {
                                                busyLabel = "Sending password reset e-mail…"
                                                isBusy = true
                                                GoogleAuthHelper.sendPasswordResetEmail(
                                                    email = email,
                                                    scope = scope,
                                                    onSuccess = { msg ->
                                                        isBusy = false
                                                        authInfo = msg
                                                    },
                                                    onError = { msg ->
                                                        isBusy = false
                                                        authError = msg
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    enabled = isOnline,
                                    variant = GlassButtonVariant.Secondary,
                                    leadingIcon = Icons.Default.Email,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("email_auth_submit_button")
                                )

                                // 1-tap Link Password to Existing Google Account (prevents duplicate accounts)
                                if (signUpCollisionEmail != null && emailMode == EmailAuthMode.SIGN_UP) {
                                    GlassButton(
                                        text = "Continue with Google & Link Password",
                                        onClick = {
                                            authError = null
                                            authInfo = null
                                            busyLabel = "Signing in with Google & linking password…"
                                            isBusy = true
                                            GoogleAuthHelper.signInWithGoogleAndLinkPassword(
                                                context = context,
                                                credentialManager = credentialManager,
                                                email = signUpCollisionEmail.orEmpty(),
                                                password = password,
                                                scope = scope,
                                                onSuccess = {
                                                    isBusy = false
                                                    signUpCollisionEmail = null
                                                },
                                                onError = { msg ->
                                                    isBusy = false
                                                    authError = msg
                                                },
                                                onCancelled = { isBusy = false }
                                            )
                                        },
                                        enabled = isOnline,
                                        leadingIcon = Icons.Default.Link,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("link_google_and_password_button")
                                    )
                                }
                            }

                            // Cloud Storage Notice
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = colors.primaryAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Cloud Sync Notice: Sign in with Google or E-mail & Password. Same e-mail addresses stay linked to one account and one set of memberships, with 150 MB offline caching on this phone.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer: Privacy Policy & Terms
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlassButton(
                        text = "Privacy Policy",
                        onClick = { onOpenLegalDoc(LegalDocType.PRIVACY_POLICY) },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("auth_privacy_policy_link")
                    )
                    GlassButton(
                        text = "Terms of Service",
                        onClick = { onOpenLegalDoc(LegalDocType.TERMS_OF_SERVICE) },
                        variant = GlassButtonVariant.Text,
                        modifier = Modifier.testTag("auth_terms_link")
                    )
                }
            }
        }
    }
}

// =============================================================================
// 1B. E-MAIL VERIFICATION GATE (Blocks data screens until E-mail is verified)
// =============================================================================
@Composable
fun EmailVerificationGateScreen(
    email: String,
    isOnline: Boolean,
    onVerified: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val colors = AppTheme.colors
    var isChecking by remember { mutableStateOf(false) }
    var isResending by remember { mutableStateOf(false) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassCard(
                    intensity = GlassIntensity.Prominent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .calmEnterOnce(index = 0)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MarkEmailRead,
                                    contentDescription = "Verify e-mail",
                                    tint = colors.primaryAccent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Text(
                            text = "Verify Your E-mail",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.primaryAccent,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "We sent a verification link to ${email.ifBlank { "your e-mail address" }}. Open the link in your inbox, then tap the button below to enter the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (!isOnline) {
                            OfflineActionNoticeBanner(
                                message = "Connect to the internet to check your e-mail verification status or resend the verification link."
                            )
                        }

                        if (errorMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FailRedContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FailRed,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (infoMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PassGreenContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PassGreen,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        GlassButton(
                            text = if (isChecking) "Checking…" else "I've Verified — Continue",
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isChecking = true
                                GoogleAuthHelper.reloadAndCheckEmailVerified(scope) { verified, err ->
                                    isChecking = false
                                    when {
                                        err != null -> errorMessage = err
                                        verified -> onVerified()
                                        else -> errorMessage = "E-mail is not verified yet. Please click the verification link in your inbox and try again."
                                    }
                                }
                            },
                            enabled = isOnline && !isChecking && !isResending,
                            leadingIcon = if (isChecking) null else Icons.Default.CheckCircle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("verify_email_continue_button")
                        )

                        GlassButton(
                            text = if (isResending) "Sending…" else "Resend Verification E-mail",
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isResending = true
                                GoogleAuthHelper.resendVerificationEmail(
                                    scope = scope,
                                    onSuccess = { msg ->
                                        isResending = false
                                        infoMessage = msg
                                    },
                                    onError = { msg ->
                                        isResending = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            enabled = isOnline && !isChecking && !isResending,
                            variant = GlassButtonVariant.Secondary,
                            leadingIcon = Icons.Default.Refresh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("resend_verification_button")
                        )

                        GlassButton(
                            text = "Sign Out / Use Another Account",
                            onClick = onSignOutClick,
                            variant = GlassButtonVariant.Text,
                            isDestructive = true,
                            leadingIcon = Icons.AutoMirrored.Filled.Logout,
                            modifier = Modifier.testTag("verify_email_sign_out_button")
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// 2. AFTER LOGIN: ORGANISATION PICKER / CREATE OR JOIN / WAITING FOR APPROVAL
// =============================================================================
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OrgPickerAndOnboardingScreen(
    state: OrgSessionUiState,
    userDisplayName: String,
    userEmail: String,
    onSelectOrg: (String) -> Unit,
    onCreateOrgClick: () -> Unit,
    onJoinOrgClick: () -> Unit,
    onRefresh: () -> Unit,
    onCancelPendingRequest: (String) -> Unit,
    onOpenLegalDoc: (LegalDocType) -> Unit,
    onDeleteAccountClick: () -> Unit,
    onSignOutClick: () -> Unit,
    adsUiState: Phase16AdsUiState = Phase16AdsUiState(),
    modifier: Modifier = Modifier
) {
    val account = state.userAccount
    val memberships = account?.memberships.orEmpty()
    val pendingRequests = account?.pendingRequests.orEmpty()
    val colors = AppTheme.colors

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Header Bar
            GlassSurface(
                shape = RoundedCornerShape(0.dp),
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = userDisplayName.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primaryAccent
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AdaptiveTitleText(
                                text = userDisplayName.ifBlank { "Signed In" },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = userEmail.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("org_picker_refresh_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh status", tint = colors.primaryAccent)
                        }
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("org_picker_signout_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out",
                                tint = colors.negativeAmount
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        SyncStatusChip(
                            status = if (!state.isOnline) SyncStatus.OFFLINE
                            else if (state.isSyncingMemberships) SyncStatus.SYNCING
                            else SyncStatus.ONLINE
                        )
                    }
                }
            }

            if (state.isLoadingAccount && account == null) {
                LoadingState(
                    itemCount = 4,
                    message = "Loading your organisations…",
                    modifier = Modifier.fillMaxSize()
                )
                return@GlassBackdropCanvas
            }

            PullToRefreshBox(
                isRefreshing = state.isSyncingMemberships,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("org_picker_pull_to_refresh")
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                if (state.errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FailRedContainer,
                            border = BorderStroke(1.dp, FailRed.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = FailRed,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // A) Existing Organisations Picker (when user belongs to 1+ organisations)
                if (memberships.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AdaptiveTitleText(
                                text = "Your Organisations",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = "Choose an organisation to open its schools, marks, and report cards.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    itemsIndexed(memberships, key = { _, item -> item.orgId }) { index, entry ->
                        OrganisationPickerCard(
                            entry = entry,
                            onClick = { onSelectOrg(entry.orgId) },
                            modifier = Modifier.calmEnterOnce(index = index)
                        )
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AdaptiveTitleText(
                                text = if (pendingRequests.isNotEmpty()) "Waiting for Approval" else "Get Started",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = if (pendingRequests.isNotEmpty())
                                    "Your request is awaiting admin approval. You can refresh anytime or create/join another organisation."
                                else
                                    "Create a new organisation for your school(s) or join an existing one with an Organisation Code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // B) Waiting for Approval / Pending Join Requests
                if (pendingRequests.isNotEmpty()) {
                    itemsIndexed(pendingRequests, key = { _, req -> "req_${req.orgId}" }) { idx, req ->
                        PendingJoinRequestCard(
                            req = req,
                            onRefresh = onRefresh,
                            onCancel = { onCancelPendingRequest(req.orgId) },
                            onReapply = onJoinOrgClick,
                            onOpenApproved = { onSelectOrg(req.orgId) },
                            modifier = Modifier.calmEnterOnce(index = memberships.size + idx)
                        )
                    }
                }

                // C) Always keep two big action cards: Create Organisation & Join an Organisation
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (memberships.isEmpty()) "Choose an Option" else "Add Another Organisation",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }

                item {
                    BigOnboardingActionCard(
                        title = "Create Organisation",
                        subtitle = "Set up a school or a group of schools, reserve your unique Organisation Code, and become the Owner.",
                        icon = Icons.Default.AddBusiness,
                        accent = colors.primaryAccent,
                        onClick = onCreateOrgClick,
                        testTag = "create_organisation_button",
                        modifier = Modifier.calmEnterOnce(index = 0)
                    )
                }

                item {
                    BigOnboardingActionCard(
                        title = "Join an Organisation",
                        subtitle = "Enter an Organisation Code to request access, or redeem an admin's one-time invite code.",
                        icon = Icons.Default.GroupAdd,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onJoinOrgClick,
                        testTag = "join_organisation_button",
                        modifier = Modifier.calmEnterOnce(index = 1)
                    )
                }

                // Local data notice if Phase 1 Room data exists on this phone
                if (state.localMigrationSummary.hasDataToUpload) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, colors.primaryAccent.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, tint = colors.primaryAccent)
                                Text(
                                    text = "Existing local data found on this phone (${state.localMigrationSummary.schoolCount} school(s), ${state.localMigrationSummary.studentCount} student(s)). After creating an organisation, you can upload it to the cloud in one tap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // D) Account & Privacy Footer
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = colors.solidBorder)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GlassButton(
                                text = "Privacy Policy",
                                onClick = { onOpenLegalDoc(LegalDocType.PRIVACY_POLICY) },
                                variant = GlassButtonVariant.Text,
                                leadingIcon = Icons.Default.Policy
                            )
                            GlassButton(
                                text = "Terms of Service",
                                onClick = { onOpenLegalDoc(LegalDocType.TERMS_OF_SERVICE) },
                                variant = GlassButtonVariant.Text
                            )
                        }
                        GlassButton(
                            text = "Delete My Account",
                            onClick = onDeleteAccountClick,
                            variant = GlassButtonVariant.Secondary,
                            isDestructive = true,
                            leadingIcon = Icons.Default.DeleteForever,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("delete_account_button")
                        )
                    }
                }
            }
            }

            // Phase 16A: Adaptive Banner strictly at bottom of Organisation Chooser (never on Login, Create Org, or Join Org)
            AdaptiveAdBannerSlot(
                eligibility = adsUiState.bannerEligibility(com.example.domain.AdScreenSurface.ORG_CHOOSER),
                canRequestAds = adsUiState.canRequestAdsFromConsent,
                bannerUnitId = adsUiState.unitIds.bannerId,
                testTagPrefix = "org_chooser"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganisationPickerCard(
    entry: CloudMembershipEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val role = OrgRole.fromRaw(entry.role)
    val colors = AppTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("org_card_${entry.orgCode}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Apartment,
                        contentDescription = null,
                        tint = colors.primaryAccent
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AdaptiveTitleText(
                    text = entry.orgName.ifBlank { entry.orgCode },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "@${entry.orgCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = role.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Enter organisation",
                tint = colors.primaryAccent
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PendingJoinRequestCard(
    req: CloudPendingRequestRef,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    onReapply: (() -> Unit)? = null,
    onOpenApproved: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isRejected = req.status.equals("rejected", ignoreCase = true)
    val isApproved = req.status.equals("approved", ignoreCase = true)
    val colors = AppTheme.colors
    val containerColor = when {
        isApproved -> PassGreenContainer
        isRejected -> FailRedContainer
        else -> AbsentAmberContainer
    }
    val borderColor = when {
        isApproved -> PassGreen.copy(alpha = 0.45f)
        isRejected -> FailRed.copy(alpha = 0.45f)
        else -> AbsentAmber.copy(alpha = 0.45f)
    }
    val statusAccent = when {
        isApproved -> PassGreen
        isRejected -> FailRed
        else -> AbsentAmber
    }
    Surface(
        shape = RoundedCornerShape(AppTheme.radii.lg),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_request_card_${req.orgCode}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when {
                        isApproved -> Icons.Default.CheckCircle
                        isRejected -> Icons.Default.Cancel
                        else -> Icons.Default.HourglassTop
                    },
                    contentDescription = null,
                    tint = statusAccent
                )
                Column(modifier = Modifier.weight(1f)) {
                    AdaptiveTitleText(
                        text = req.orgName.ifBlank { req.orgCode },
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            isApproved -> PassGreen
                            isRejected -> FailRed
                            else -> Color(0xFF4E2D00)
                        }
                    )
                    Text(
                        text = when {
                            isApproved -> "Approved — your access is ready"
                            isRejected -> "Request was not approved"
                            else -> "Waiting for approval from the school owner or admin"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            isApproved -> PassGreen
                            isRejected -> FailRed
                            else -> Color(0xFF6B4200)
                        }
                    )
                }
            }
            if (isRejected && req.rejectionReason.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.solidSubtleSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rejection_reason_box_${req.orgCode}")
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Note from admin:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = FailRed
                        )
                        Text(
                            text = req.rejectionReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
            Text(
                text = when {
                    isApproved -> "Tap Open Organisation to start working with the permissions granted by your admin."
                    isRejected -> "You can dismiss this card or send a new join request later."
                    else -> "School and student data remain completely hidden until an owner or admin approves your request."
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isApproved && onOpenApproved != null) {
                    GlassButton(
                        text = "Open Organisation",
                        onClick = onOpenApproved,
                        variant = GlassButtonVariant.Primary,
                        modifier = Modifier.testTag("open_approved_org_${req.orgCode}")
                    )
                } else {
                    GlassButton(
                        text = "Check Status",
                        onClick = onRefresh,
                        variant = GlassButtonVariant.Secondary,
                        leadingIcon = Icons.Default.Refresh,
                        modifier = Modifier.testTag("check_status_${req.orgCode}")
                    )
                    if (isRejected && onReapply != null) {
                        GlassButton(
                            text = "Send New Request",
                            onClick = onReapply,
                            variant = GlassButtonVariant.Primary,
                            modifier = Modifier.testTag("reapply_request_${req.orgCode}")
                        )
                    }
                    GlassButton(
                        text = if (isRejected) "Dismiss" else "Cancel Request",
                        onClick = onCancel,
                        variant = GlassButtonVariant.Text,
                        isDestructive = true,
                        modifier = Modifier.testTag("cancel_request_${req.orgCode}")
                    )
                }
            }
        }
    }
}

@Composable
private fun BigOnboardingActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AdaptiveTitleText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = title,
                tint = accent
            )
        }
    }
}

// =============================================================================
// 3. CREATE ORGANISATION SCREEN (Live code check + First School + <150 KB logo)
// =============================================================================
@Composable
fun CreateOrganisationScreen(
    state: OrgSessionUiState,
    defaultEmail: String,
    onCheckCode: (String) -> Unit,
    onSubmit: (
        orgName: String,
        orgCode: String,
        contactMobile: String,
        contactEmail: String,
        schoolName: String,
        schoolAddress: String,
        schoolMobile: String,
        schoolEmail: String,
        schoolLogoBase64: String
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = AppTheme.colors

    var orgName by remember { mutableStateOf("") }
    var orgCode by remember { mutableStateOf("") }
    var contactMobile by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf(defaultEmail) }

    var schoolName by remember { mutableStateOf("") }
    var schoolAddress by remember { mutableStateOf("") }
    var schoolMobile by remember { mutableStateOf("") }
    var schoolEmail by remember { mutableStateOf(defaultEmail) }
    var schoolLogoBase64 by remember { mutableStateOf("") }
    var logoInfoText by remember { mutableStateOf("No logo chosen (optional, auto-resized under 150 KB)") }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.encodeUriToBase64Under150Kb(context, uri)
                }
                if (encoded != null) {
                    schoolLogoBase64 = encoded
                    val kb = (ImageUtils.estimateDecodedBytes(encoded) / 1024).coerceAtLeast(1)
                    logoInfoText = "Logo ready (~$kb KB, under 150 KB limit)"
                } else {
                    logoInfoText = "Could not load selected image"
                }
            }
        }
    }

    val isCodeAvailable = state.codeCheckState is OrgCodeCheckState.Available
    val canSubmit = !state.isSubmitting &&
        orgName.trim().length >= 2 &&
        isCodeAvailable &&
        schoolName.trim().isNotEmpty()

    val codeCheckSupportText = when (val c = state.codeCheckState) {
        OrgCodeCheckState.Idle -> "4–30 chars: lowercase letters, digits, hyphens"
        is OrgCodeCheckState.Checking -> "Checking availability for '${c.normalized}'…"
        is OrgCodeCheckState.Available -> "✓ '${c.normalized}' is available!"
        is OrgCodeCheckState.Taken -> "✗ '${c.normalized}' is already taken. Try another code."
        is OrgCodeCheckState.Invalid -> c.reason
        is OrgCodeCheckState.Error -> c.message
    }
    val codeCheckIsError = state.codeCheckState is OrgCodeCheckState.Taken ||
        state.codeCheckState is OrgCodeCheckState.Invalid ||
        state.codeCheckState is OrgCodeCheckState.Error

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassSurface(
                shape = RoundedCornerShape(0.dp),
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_org_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        AdaptiveTitleText(
                            text = "Create Organisation",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryAccent
                        )
                        Text(
                            text = "You will become the Owner with full access",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!state.isOnline) {
                    OfflineActionNoticeBanner(
                        message = "Creating an organisation and reserving a unique Organisation Code requires an internet connection."
                    )
                }

                if (state.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FailRedContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = FailRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Section 1: Organisation Details
                GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 0)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdaptiveTitleText(
                            text = "1. Organisation Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryAccent
                        )
                        GlassTextField(
                            value = orgName,
                            onValueChange = { orgName = it },
                            label = "Organisation Name *",
                            placeholder = "e.g. Your School Organisation",
                            singleLine = true,
                            modifier = Modifier.testTag("create_org_name_input")
                        )
                        GlassTextField(
                            value = orgCode,
                            onValueChange = { raw ->
                                val cleaned = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(30)
                                orgCode = cleaned
                                onCheckCode(cleaned)
                            },
                            label = "Unique Organisation Code *",
                            placeholder = "e.g. your-school-code",
                            supportingText = codeCheckSupportText,
                            isError = codeCheckIsError,
                            singleLine = true,
                            modifier = Modifier.testTag("create_org_code_input")
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth >= 460.dp) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        GlassTextField(
                                            value = contactMobile,
                                            onValueChange = { contactMobile = it.take(40) },
                                            label = "Contact Mobile",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        GlassTextField(
                                            value = contactEmail,
                                            onValueChange = { contactEmail = it.take(160) },
                                            label = "Contact Email",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassTextField(
                                        value = contactMobile,
                                        onValueChange = { contactMobile = it.take(40) },
                                        label = "Contact Mobile",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true
                                    )
                                    GlassTextField(
                                        value = contactEmail,
                                        onValueChange = { contactEmail = it.take(160) },
                                        label = "Contact Email",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 2: First School Details
                GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 1)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdaptiveTitleText(
                            text = "2. First School Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryAccent
                        )
                        Text(
                            text = "You can add more schools anytime later from the Schools screen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        GlassTextField(
                            value = schoolName,
                            onValueChange = { schoolName = it.take(120) },
                            label = "School Name *",
                            placeholder = "e.g. Your School Name",
                            singleLine = true,
                            modifier = Modifier.testTag("create_org_school_name_input")
                        )
                        GlassTextField(
                            value = schoolAddress,
                            onValueChange = { schoolAddress = it.take(300) },
                            label = "School Address",
                            singleLine = false,
                            maxLines = 2
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth >= 460.dp) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        GlassTextField(
                                            value = schoolMobile,
                                            onValueChange = { schoolMobile = it.take(40) },
                                            label = "School Mobile",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        GlassTextField(
                                            value = schoolEmail,
                                            onValueChange = { schoolEmail = it.take(160) },
                                            label = "School Email",
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true
                                        )
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassTextField(
                                        value = schoolMobile,
                                        onValueChange = { schoolMobile = it.take(40) },
                                        label = "School Mobile",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true
                                    )
                                    GlassTextField(
                                        value = schoolEmail,
                                        onValueChange = { schoolEmail = it.take(160) },
                                        label = "School Email",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true
                                    )
                                }
                            }
                        }

                        // School Logo Picker (< 150 KB)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SchoolLogoAvatar(
                                logoBase64 = schoolLogoBase64,
                                schoolName = schoolName.ifBlank { "School" },
                                size = 56.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                GlassButton(
                                    text = if (schoolLogoBase64.isBlank()) "Upload School Logo" else "Change Logo",
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    variant = GlassButtonVariant.Secondary,
                                    leadingIcon = Icons.Default.PhotoLibrary,
                                    modifier = Modifier.testTag("create_org_pick_logo_button")
                                )
                                Text(
                                    text = logoInfoText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                GlassButton(
                    text = if (state.isSubmitting) "Creating Organisation…" else "Create Organisation & Enter App",
                    onClick = {
                        onSubmit(
                            orgName,
                            orgCode,
                            contactMobile,
                            contactEmail,
                            schoolName,
                            schoolAddress,
                            schoolMobile,
                            schoolEmail,
                            schoolLogoBase64
                        )
                    },
                    enabled = canSubmit,
                    leadingIcon = if (state.isSubmitting) null else Icons.Default.CheckCircle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("create_org_submit_button")
                )
            }
        }
    }
}

// =============================================================================
// 4. JOIN AN ORGANISATION SCREEN (Request Approval OR One-Time Invite Code)
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinOrganisationScreen(
    state: OrgSessionUiState,
    defaultDisplayName: String,
    onLookupCode: (String) -> Unit,
    onResetLookup: () -> Unit,
    onSubmitJoinRequest: (
        orgLookup: com.example.data.cloud.CloudOrgCodeLookup,
        displayName: String,
        phone: String,
        message: String
    ) -> Unit,
    onRedeemInviteCode: (orgCode: String, inviteCode: String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val colors = AppTheme.colors

    var selectedTab by remember { mutableIntStateOf(0) }
    var orgCodeInput by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf(defaultDisplayName) }
    var phone by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    var inviteOrgCode by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassSurface(
                shape = RoundedCornerShape(0.dp),
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("join_org_back")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AdaptiveTitleText(
                                text = "Join an Organisation",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryAccent
                            )
                            Text(
                                text = "Request admin approval or redeem a one-time invite",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    GlassScrollableTabStrip(
                        selectedTabIndex = selectedTab,
                        tabs = listOf(
                            "Request Access" to "join_tab_request",
                            "Invite Code" to "join_tab_invite"
                        ),
                        onSelectTab = { selectedTab = it }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!state.isOnline) {
                    OfflineActionNoticeBanner(
                        message = "Looking up an organisation, sending a join request, or redeeming an invite code requires an internet connection."
                    )
                }

                if (state.errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FailRedContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = FailRed,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (selectedTab == 0) {
                    // TAB 1: Lookup by Org Code -> Show ONLY org name -> Send join request
                    GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 0)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdaptiveTitleText(
                                text = "Find Organisation by Code",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primaryAccent
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    GlassTextField(
                                        value = orgCodeInput,
                                        onValueChange = { raw ->
                                            orgCodeInput = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(30)
                                            if (state.joinLookupState !is JoinOrgLookupState.Idle) onResetLookup()
                                        },
                                        label = "Organisation Code",
                                        placeholder = "e.g. your-school-code",
                                        singleLine = true,
                                        modifier = Modifier.testTag("join_org_code_input")
                                    )
                                }
                                GlassButton(
                                    text = "Find",
                                    onClick = { onLookupCode(orgCodeInput) },
                                    enabled = orgCodeInput.length >= 4 && state.joinLookupState !is JoinOrgLookupState.Searching,
                                    leadingIcon = Icons.Default.Search,
                                    modifier = Modifier
                                        .heightIn(min = 54.dp)
                                        .testTag("join_org_lookup_button")
                                )
                            }

                            when (val lookup = state.joinLookupState) {
                                JoinOrgLookupState.Idle -> {
                                    Text(
                                        text = "Ask your school admin for the Organisation Code. For privacy, only the organisation name is displayed before approval.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                                is JoinOrgLookupState.Searching -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Text("Looking up '${lookup.code}'…", style = MaterialTheme.typography.bodySmall, color = colors.textPrimary)
                                    }
                                }
                                is JoinOrgLookupState.NotFound -> {
                                    Text(
                                        text = "No organisation found with code '${lookup.code}'. Please verify the code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FailRed
                                    )
                                }
                                is JoinOrgLookupState.Invalid -> {
                                    Text(lookup.reason, style = MaterialTheme.typography.bodySmall, color = FailRed)
                                }
                                is JoinOrgLookupState.Error -> {
                                    Text(lookup.message, style = MaterialTheme.typography.bodySmall, color = FailRed)
                                }
                                is JoinOrgLookupState.Found -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = PassGreenContainer,
                                        border = BorderStroke(1.dp, PassGreen.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PassGreen)
                                            Column {
                                                Text(
                                                    text = "Organisation Found",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PassGreen,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                AdaptiveTitleText(
                                                    text = lookup.org.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textPrimary
                                                )
                                            }
                                        }
                                    }

                                    GlassTextField(
                                        value = displayName,
                                        onValueChange = {
                                            displayName = it.take(120)
                                            formError = null
                                        },
                                        label = "Your Full Name *",
                                        singleLine = true,
                                        modifier = Modifier.testTag("join_name_input")
                                    )

                                    GlassTextField(
                                        value = phone,
                                        onValueChange = { raw ->
                                            phone = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                                            formError = null
                                        },
                                        label = "Phone Number *",
                                        placeholder = "e.g. 9876543210",
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.testTag("join_phone_input")
                                    )

                                    GlassTextField(
                                        value = message,
                                        onValueChange = {
                                            message = it.take(400)
                                            formError = null
                                        },
                                        label = "Short Message (what you teach or do)",
                                        placeholder = "e.g. Class 5 Math teacher / Office fee desk",
                                        singleLine = false,
                                        maxLines = 4,
                                        modifier = Modifier.testTag("join_message_input")
                                    )

                                    Text(
                                        text = "The school owner or admin will choose your role and permissions after reviewing your request.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )

                                    if (formError != null) {
                                        Text(
                                            text = formError!!,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FailRed,
                                            modifier = Modifier.testTag("join_form_error")
                                        )
                                    }

                                    val validationError = com.example.domain.JoinRequestFormValidator.validate(displayName, phone, message)
                                    GlassButton(
                                        text = if (state.isSubmitting) "Sending Request…" else "Send Join Request",
                                        onClick = {
                                            if (validationError != null) {
                                                formError = validationError
                                            } else {
                                                formError = null
                                                onSubmitJoinRequest(lookup.org, displayName.trim(), phone.trim(), message.trim())
                                            }
                                        },
                                        enabled = !state.isSubmitting,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("submit_join_request_button")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // TAB 2: One-Time Invite Code (Instant join without waiting for approval)
                    GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 0)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, tint = colors.primaryAccent)
                                AdaptiveTitleText(
                                    text = "Redeem One-Time Invite Code",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.primaryAccent
                                )
                            }
                            Text(
                                text = "If your school admin gave you a one-time expiring invite code, enter it below to join immediately with preset permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            GlassTextField(
                                value = inviteOrgCode,
                                onValueChange = { raw ->
                                    inviteOrgCode = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }.take(30)
                                },
                                label = "Organisation Code *",
                                placeholder = "e.g. your-school-code",
                                singleLine = true,
                                modifier = Modifier.testTag("invite_org_code_input")
                            )
                            GlassTextField(
                                value = inviteCode,
                                onValueChange = { raw ->
                                    inviteCode = raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(16)
                                },
                                label = "One-Time Invite Code *",
                                placeholder = "e.g. K7M9P2QR",
                                singleLine = true,
                                modifier = Modifier.testTag("invite_secret_code_input")
                            )
                            GlassButton(
                                text = if (state.isSubmitting) "Joining Organisation…" else "Join Immediately",
                                onClick = { onRedeemInviteCode(inviteOrgCode, inviteCode) },
                                enabled = !state.isSubmitting && inviteOrgCode.length >= 4 && inviteCode.length >= 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("redeem_invite_button")
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 5. TEACHER FIRST-LOGIN PROFILE ONBOARDING SCREEN
// =============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherProfileOnboardingScreen(
    orgName: String,
    member: CloudMember,
    availableClasses: List<String>,
    availableSubjects: List<String>,
    onSaveProfile: (
        name: String,
        mobile: String,
        photoBase64: String,
        requestedSubjects: List<String>,
        requestedClasses: List<String>
    ) -> Unit,
    onSwitchOrg: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = AppTheme.colors

    var name by remember(member.name) { mutableStateOf(member.name) }
    var mobile by remember(member.mobile) { mutableStateOf(member.mobile) }
    var photoBase64 by remember(member.teacherPhotoBase64) { mutableStateOf(member.teacherPhotoBase64) }
    var customSubject by remember { mutableStateOf("") }
    var customClass by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val selectedSubjects = remember {
        mutableStateListOf<String>().apply { addAll(member.requestedSubjects) }
    }
    val selectedClasses = remember {
        mutableStateListOf<String>().apply { addAll(member.requestedClasses) }
    }

    val subjectChips = remember(availableSubjects, selectedSubjects.toList()) {
        val base = availableSubjects.ifEmpty {
            listOf("ENGLISH", "HINDI", "MATHEMATICS", "SCIENCE", "SOCIAL SCIENCE", "COMPUTER", "G.K.")
        }
        (base + selectedSubjects).distinct()
    }
    val classChips = remember(availableClasses, selectedClasses.toList()) {
        val base = availableClasses.ifEmpty { DefaultSchoolTemplate.allDefaultClasses }
        (base + selectedClasses).distinct()
    }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.encodeUriToBase64Under150Kb(context, uri)
                }
                if (encoded != null) photoBase64 = encoded
            }
        }
    }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassSurface(
                shape = RoundedCornerShape(0.dp),
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AdaptiveTitleText(
                            text = "Complete Your Teacher Profile",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.primaryAccent
                        )
                        Text(
                            text = orgName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassButton(
                        text = "Switch Org",
                        onClick = onSwitchOrg,
                        variant = GlassButtonVariant.Text
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 0)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StudentPhotoThumbnail(
                                photoBase64 = photoBase64,
                                studentName = name.ifBlank { "T" },
                                size = 64.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                GlassButton(
                                    text = if (photoBase64.isBlank()) "Add Photo (Optional)" else "Change Photo",
                                    onClick = {
                                        photoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    variant = GlassButtonVariant.Secondary,
                                    leadingIcon = Icons.Default.PhotoCamera,
                                    modifier = Modifier.testTag("teacher_profile_photo_button")
                                )
                                Text(
                                    text = "Resized automatically under 150 KB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        GlassTextField(
                            value = name,
                            onValueChange = { name = it.take(120) },
                            label = "Full Name *",
                            leadingIcon = Icons.Default.Person,
                            singleLine = true,
                            modifier = Modifier.testTag("teacher_profile_name_input")
                        )

                        GlassTextField(
                            value = mobile,
                            onValueChange = { mobile = it.take(40) },
                            label = "Mobile Number",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.testTag("teacher_profile_mobile_input")
                        )
                    }
                }

                // Subjects you teach
                GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 1)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdaptiveTitleText(
                            text = "Subjects You Teach (Requested)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryAccent
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            subjectChips.forEach { sub ->
                                val picked = sub in selectedSubjects
                                GlassChip(
                                    label = sub,
                                    selected = picked,
                                    onClick = {
                                        if (picked) selectedSubjects.remove(sub) else selectedSubjects.add(sub)
                                    }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                GlassTextField(
                                    value = customSubject,
                                    onValueChange = { customSubject = it.take(40) },
                                    label = "Add another subject",
                                    singleLine = true
                                )
                            }
                            GlassButton(
                                text = "Add",
                                onClick = {
                                    val c = customSubject.trim().uppercase()
                                    if (c.isNotEmpty() && c !in selectedSubjects) selectedSubjects.add(c)
                                    customSubject = ""
                                },
                                variant = GlassButtonVariant.Secondary
                            )
                        }
                    }
                }

                // Classes you teach
                GlassCard(modifier = Modifier.fillMaxWidth().calmEnterOnce(index = 2)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdaptiveTitleText(
                            text = "Classes You Teach (Requested)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryAccent
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            classChips.forEach { cls ->
                                val picked = cls in selectedClasses
                                GlassChip(
                                    label = cls,
                                    selected = picked,
                                    onClick = {
                                        if (picked) selectedClasses.remove(cls) else selectedClasses.add(cls)
                                    }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                GlassTextField(
                                    value = customClass,
                                    onValueChange = { customClass = it.take(24) },
                                    label = "Add another class (e.g. 9th)",
                                    singleLine = true
                                )
                            }
                            GlassButton(
                                text = "Add",
                                onClick = {
                                    val c = customClass.trim()
                                    if (c.isNotEmpty() && c !in selectedClasses) selectedClasses.add(c)
                                    customClass = ""
                                },
                                variant = GlassButtonVariant.Secondary
                            )
                        }
                    }
                }

                GlassButton(
                    text = if (isSaving) "Saving Profile…" else "Save Profile & Enter School",
                    onClick = {
                        isSaving = true
                        onSaveProfile(name, mobile, photoBase64, selectedSubjects.toList(), selectedClasses.toList())
                    },
                    enabled = !isSaving && name.trim().isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("save_teacher_profile_button")
                )
            }
        }
    }
}

// =============================================================================
// 6. PRIVACY POLICY, SUPPORT, ACCOUNT DELETION & TERMS SCREEN (Play Store Readiness)
// =============================================================================
@Composable
fun PrivacyAndTermsScreen(
    docType: LegalDocType,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val uriHandler = LocalUriHandler.current
    val colors = AppTheme.colors
    val externalUrl = when (docType) {
        LegalDocType.PRIVACY_POLICY -> LegalConfig.PRIVACY_POLICY_URL
        LegalDocType.SUPPORT -> LegalConfig.SUPPORT_URL
        LegalDocType.DELETE_ACCOUNT -> LegalConfig.DELETE_ACCOUNT_URL
        LegalDocType.TERMS_OF_SERVICE -> LegalConfig.PRIVACY_POLICY_URL
    }

    GlassBackdropCanvas(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassSurface(
                shape = RoundedCornerShape(0.dp),
                intensity = GlassIntensity.Prominent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("legal_doc_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    AdaptiveTitleText(
                        text = docType.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.primaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (docType) {
                    LegalDocType.PRIVACY_POLICY -> {
                        LegalSectionCard(
                            title = "1. What Data This App Collects / कौन-सा डेटा एकत्र होता है",
                            body = "Account details (name, email, Firebase user ID) and authorised school records entered by your staff: school info & logos, student profiles (including DOB for academic records & in-app birthday wishes), guardian & authorised pickup person names/relations/mobile numbers, optional compressed photos (<150 KB, including student/staff avatars, expense bills, class diary blackboard/homework photos, and optional authorised pickup person or visitor photos), attendance, exam marks, class diary entries, sensitive student remarks & Parent-Teacher Meeting (PTM) notes/decisions, early leave gate passes, visitor register entries, fee receipts, cash book & admission enquiries, and staff salary records (Owner/permitted Admin only)."
                        )
                        LegalSectionCard(
                            title = "2. Storage, Sync & Local Cache / डेटा कहाँ सेव रहता है",
                            body = "Records are stored in Google Firebase (Firebase Authentication & Cloud Firestore) and cached on this phone for offline use. Signing out or deleting your account clears this phone's offline cache."
                        )
                        LegalSectionCard(
                            title = "3. Who Can See Data / डेटा कौन देख सकता है",
                            body = "Data is strictly isolated per organisation and role. Teachers only see schools, sections, and modules explicitly enabled by their Organisation Owner or Admin. We never sell or rent user or student data to third parties."
                        )
                        LegalSectionCard(
                            title = "4. Children's Data Note / बच्चों के डेटा की सूचना",
                            body = "This app is designed strictly for adult school staff (owners, principals, teachers, fee clerks)—not for children to use directly. Student academic records are managed exclusively by authorised school staff."
                        )
                        LegalSectionCard(
                            title = "5. Advertising, School Subscriptions & Consent / विज्ञापन, स्कूल सब्सक्रिप्शन और सहमति",
                            body = "Free organisations may see limited, workplace-safe Google AdMob ads only on Today home, organisation/school choosers, student list, teacher list, report list, and timetable view, plus an optional capped interstitial after finishing a task (closing a finished PDF preview or returning from a list) and optional rewarded ads for temporary ad-free time (विज्ञापन-रहित समय). Ads never appear on login, settings, subscription screen, account deletion, open PDF previews, printed/shared PDFs, or any data-entry, fee, salary, attendance-taking, marks, cash book, receipt, certificate, or transport screen. School Owners can optionally purchase a Google Play school subscription (school_ad_free) to remove all ads for every member; Google Play handles all payment details directly, and all school work features stay 100% free with or without a subscription. We never share student, guardian, staff, or school records, emails, names, phone numbers, or user IDs with the ad SDK. Manage consent anytime under Settings → Privacy and ad choices or Android Settings → Google → Ads."
                        )
                        LegalSectionCard(
                            title = "6. Retention, Deletion & Contact / संपर्क और डेटा हटाना",
                            body = "Last Updated / अंतिम अपडेट: ${LegalConfig.LAST_UPDATED_EN} (${LegalConfig.LAST_UPDATED_HI})\nUse Settings → Account → Delete My Account anytime to delete your account. Contact email: ${LegalConfig.CONTACT_EMAIL_PLACEHOLDER}"
                        )
                    }

                    LegalDocType.SUPPORT -> {
                        LegalSectionCard(
                            title = "Support Contact / सहायता संपर्क",
                            body = "Last Updated / अंतिम अपडेट: ${LegalConfig.LAST_UPDATED_EN} (${LegalConfig.LAST_UPDATED_HI})\nFor school onboarding, sign-in help, or account deletion requests (if you no longer have the app installed), email: ${LegalConfig.CONTACT_EMAIL_PLACEHOLDER}"
                        )
                        LegalSectionCard(
                            title = "Common Quick Fixes / सामान्य समाधान",
                            body = "• Offline saves: Marks, attendance, and fees save on this device first and upload automatically when internet reconnects.\n• Missing access: Ask your school's Owner or Admin to open Members and enable the required school/module permission.\n• Backup before big changes: Owners/Admins can export a full JSON + CSV backup from Home or Settings."
                        )
                    }

                    LegalDocType.DELETE_ACCOUNT -> {
                        LegalSectionCard(
                            title = "How to Delete In-App / ऐप से खाता कैसे हटाएँ",
                            body = "1. Open Settings → Account → Delete My Account (or Organisation Picker → Delete My Account).\n2. Review what will be deleted (your login, profile, memberships, teacher scopes, and device cache).\n3. Re-authenticate with your Password or Google Sign-In."
                        )
                        LegalSectionCard(
                            title = "Normal Member vs Organisation Owner",
                            body = "• Normal member (Teacher / Fee Clerk / Admin): School records you entered remain for school continuity, and your author name appears as \"deleted user\".\n• Only Owner of an organisation: Transfer ownership to another Admin in Members first, OR explicitly tick whole-organisation deletion and type the organisation code to remove the entire organisation and all school data."
                        )
                        LegalSectionCard(
                            title = "Request by Email (If App Uninstalled)",
                            body = "Email ${LegalConfig.CONTACT_EMAIL_PLACEHOLDER} from your registered account email with subject \"Delete Account Request\" and mention your Organisation Code."
                        )
                    }

                    LegalDocType.TERMS_OF_SERVICE -> {
                        LegalSectionCard(
                            title = "1. Intended Use",
                            body = "This application is intended for authorised school owners, administrators, office clerks, and teachers to manage school operations and academic report cards."
                        )
                        LegalSectionCard(
                            title = "2. Organisation Ownership & Backups",
                            body = "Organisation Owners and Admins are responsible for approving staff members, assigning module/school permissions accurately, and keeping periodic JSON backups."
                        )
                        LegalSectionCard(
                            title = "3. Offline Cache & Revocation",
                            body = "Last Updated / अंतिम अपडेट: ${LegalConfig.LAST_UPDATED_EN} (${LegalConfig.LAST_UPDATED_HI})\nWhen an Admin removes a member, access is blocked immediately on Firebase servers and local cache clears when the member's phone connects to the internet."
                        )
                    }
                }

                GlassButton(
                    text = "Email Support (${LegalConfig.CONTACT_EMAIL_PLACEHOLDER})",
                    onClick = {
                        runCatching {
                            uriHandler.openUri("mailto:${LegalConfig.CONTACT_EMAIL_PLACEHOLDER}")
                        }
                    },
                    variant = GlassButtonVariant.Secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("legal_doc_contact_email_button")
                )

                if (LegalConfig.isConfiguredUrl(externalUrl)) {
                    GlassButton(
                        text = "Open Web Page",
                        onClick = { runCatching { uriHandler.openUri(externalUrl) } },
                        variant = GlassButtonVariant.Secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("legal_doc_open_web_button")
                    )
                } else {
                    Text(
                        text = "Public web URL placeholder: $externalUrl (host the files in repo public/ folder and update LegalConfig.kt before Play release).",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(title: String, body: String) {
    val colors = AppTheme.colors
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AdaptiveTitleText(title, style = MaterialTheme.typography.titleSmall, color = colors.primaryAccent)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}

