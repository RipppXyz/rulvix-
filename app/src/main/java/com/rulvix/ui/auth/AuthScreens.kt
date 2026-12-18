package com.rulvix.ui.auth

import android.accounts.AccountManager
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rulvix.ui.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val NetflixRed = Color(0xFFE50914)
private val FieldGrey = Color(0xFF333333)

private const val STAGE_WELCOME = 0
private const val STAGE_SIGN_IN = 1
private const val STAGE_SIGN_UP = 2
private const val STAGE_PROFILE = 3

/**
 * Entry flow shown on first launch:
 * Welcome (Google / Guest, poster wall on top) -> Sign in or Create account (Google only)
 * -> the existing profile + customize onboarding ([onboardingContent]).
 * Guest skips the password step completely.
 */
@Composable
fun AuthFlowHost(
    onboardingContent: @Composable (exitToAuth: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val viewModel: OnboardingViewModel = viewModel()
    val postersState by viewModel.postersState.collectAsState()
    val posterUrls = remember(postersState) {
        (postersState.topRowPosters + postersState.bottomRowPosters).map { it.posterUrl }.distinct()
    }

    var stage by rememberSaveable {
        mutableIntStateOf(
            if (LocalAccountStore.mode(context) != LocalAccountStore.Mode.NONE) STAGE_PROFILE else STAGE_WELCOME
        )
    }
    var prefillEmail by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    fun onGoogleEmail(email: String) {
        prefillEmail = email
        notice = null
        stage = if (LocalAccountStore.hasAccount(context, email)) STAGE_SIGN_IN else STAGE_SIGN_UP
    }

    val phoneChooser = rememberGoogleAccountPicker { email, failed ->
        when {
            email != null -> onGoogleEmail(email)
            failed -> {
                prefillEmail = ""
                notice = "Couldn't open the Google account picker on this phone. Type your Gmail below."
                stage = STAGE_SIGN_UP
            }
            else -> Unit
        }
    }

    val pickGoogle: () -> Unit = {
        if (GoogleSignIn.isConfigured(context)) {
            scope.launch {
                when (val r = GoogleSignIn.signIn(context)) {
                    is GoogleSignIn.Result.Success -> {
                        // Best effort: link this Google login to the cloud so watchlist/progress follow the account.
                        try {
                            com.rulvix.data.sync.supabase.SupabaseSyncManager
                                .getInstance(context.applicationContext)
                                .signInWithGoogleIdToken(r.idToken)
                        } catch (_: Throwable) {
                        }
                        onGoogleEmail(r.email)
                    }
                    is GoogleSignIn.Result.Cancelled -> Unit
                    is GoogleSignIn.Result.Failed -> {
                        notice = "Google sign-in failed (" + r.message + "). Using the phone account picker instead."
                        phoneChooser()
                    }
                }
            }
        } else {
            phoneChooser()
        }
    }

    BackHandler(enabled = stage == STAGE_SIGN_IN || stage == STAGE_SIGN_UP) {
        stage = STAGE_WELCOME
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
        label = "authStage",
        modifier = Modifier.fillMaxSize().background(Color.Black),
    ) { target ->
        when (target) {
            STAGE_WELCOME -> WelcomeScreen(
                posterUrls = posterUrls,
                onGoogle = pickGoogle,
                onGuest = {
                    LocalAccountStore.startGuest(context)
                    stage = STAGE_PROFILE
                },
            )

            STAGE_SIGN_IN, STAGE_SIGN_UP -> NetflixAuthScreen(
                isSignUp = target == STAGE_SIGN_UP,
                initialEmail = prefillEmail,
                notice = notice,
                onSubmit = { email, password ->
                    if (target == STAGE_SIGN_UP) {
                        LocalAccountStore.register(context, email, password)
                        null
                    } else if (LocalAccountStore.verifyAndSignIn(context, email, password)) {
                        null
                    } else {
                        "Incorrect password. Try again or reset it."
                    }
                },
                onSuccess = { stage = STAGE_PROFILE },
                onSwitchMode = { email ->
                    prefillEmail = email
                    notice = null
                    stage = if (target == STAGE_SIGN_UP) STAGE_SIGN_IN else STAGE_SIGN_UP
                },
                onForgot = { email ->
                    if (email.isNotBlank()) LocalAccountStore.forgetAccount(context, email)
                    prefillEmail = email
                    notice = "Saved account removed. Create it again with a new password."
                    stage = STAGE_SIGN_UP
                },
                onBack = { stage = STAGE_WELCOME },
            )

            else -> onboardingContent {
                LocalAccountStore.signOut(context)
                stage = STAGE_WELCOME
            }
        }
    }
}

/**
 * Opens Android's own account chooser filtered to Google accounts. It needs no extra permission and
 * no Google SDK; it only hands back the e-mail of the account the user taps.
 * Callback: (email, failed). `failed` is true when the chooser could not be opened at all.
 */
@Composable
fun rememberGoogleAccountPicker(onResult: (email: String?, failed: Boolean) -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode == Activity.RESULT_OK && !name.isNullOrBlank()) {
            latest(name, false)
        } else {
            latest(null, false)
        }
    }
    return remember(launcher) {
        {
            try {
                val intent = AccountManager.newChooseAccountIntent(
                    null, null, arrayOf("com.google"), null, null, null, null
                )
                launcher.launch(intent)
            } catch (_: Exception) {
                latest(null, true)
            }
        }
    }
}

@Composable
fun WelcomeScreen(
    posterUrls: List<String>,
    onGoogle: () -> Unit,
    onGuest: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        RotatingPosterWall(
            posterUrls = posterUrls,
            modifier = Modifier.statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x99000000),
                        0.28f to Color.Transparent,
                        0.50f to Color(0xCC000000),
                        0.66f to Color.Black,
                        1f to Color.Black,
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "RULVIX",
                color = NetflixRed,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Movies, series and anime.\nAll in one place.",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            AuthButton(
                text = "Continue with Google",
                onClick = onGoogle,
                container = Color.White,
                contentColor = Color.Black,
                leading = {
                    Box(
                        modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(0xFFF1F3F4)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("G", color = Color(0xFF4285F4), fontSize = 15.sp, fontWeight = FontWeight.Black)
                    }
                },
            )
            Spacer(Modifier.height(12.dp))
            AuthButton(
                text = "Continue as Guest",
                onClick = onGuest,
                container = Color(0x66808080),
                contentColor = Color.White,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Guest needs no password. Everything stays on this phone.",
                color = Color(0xFFB3B3B3),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AuthButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) container else container.copy(alpha = 0.5f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.size(10.dp))
        }
        Text(text = text, color = contentColor, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Netflix-style sign in / create account page (black page, grey fields, red button). */
@Composable
fun NetflixAuthScreen(
    isSignUp: Boolean,
    initialEmail: String,
    notice: String?,
    onSubmit: (email: String, password: String) -> String?,
    onSuccess: () -> Unit,
    onSwitchMode: (email: String) -> Unit,
    onForgot: (email: String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        val e = email.trim()
        emailError = if (android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()) null else "Enter a valid email address."
        passwordError = when {
            password.isEmpty() -> "Enter your password."
            isSignUp && password.length < 6 -> "Use at least 6 characters."
            else -> null
        }
        confirmError = if (isSignUp && confirm != password) "Passwords don't match." else null
        if (emailError != null || passwordError != null || confirmError != null) return
        busy = true
        scope.launch {
            val error = withContext(Dispatchers.Default) { onSubmit(e, password) }
            busy = false
            if (error == null) onSuccess() else passwordError = error
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Spacer(Modifier.size(4.dp))
            Text("RULVIX", color = NetflixRed, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = if (isSignUp) "Create your account" else "Sign In",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
        )
        if (isSignUp) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Add your Gmail and a password you will use to sign in. Next you set up your profile.",
                color = Color(0xFFB3B3B3),
                fontSize = 14.sp,
            )
        }
        if (!notice.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(text = notice, color = Color(0xFFFFB74D), fontSize = 13.sp)
        }
        Spacer(Modifier.height(24.dp))

        AuthField(
            value = email,
            onValueChange = { email = it; emailError = null },
            label = "Gmail",
            error = emailError,
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(14.dp))
        AuthField(
            value = password,
            onValueChange = { password = it; passwordError = null },
            label = "Password",
            error = passwordError,
            keyboardType = KeyboardType.Password,
            imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = Color(0xFFB3B3B3),
                    )
                }
            },
            onDone = { if (!isSignUp) submit() },
        )
        if (isSignUp) {
            Spacer(Modifier.height(14.dp))
            AuthField(
                value = confirm,
                onValueChange = { confirm = it; confirmError = null },
                label = "Confirm password",
                error = confirmError,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                onDone = { submit() },
            )
        }
        Spacer(Modifier.height(24.dp))
        AuthButton(
            text = if (busy) "Please wait..." else if (isSignUp) "Continue" else "Sign In",
            onClick = { submit() },
            container = NetflixRed,
            contentColor = Color.White,
            enabled = !busy,
        )
        if (!isSignUp) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Need help?",
                color = Color(0xFFB3B3B3),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable(role = Role.Button) { showHelp = true }
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
        Row(modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(
                text = if (isSignUp) "Already have an account? " else "New to Rulvix? ",
                color = Color(0xFF8C8C8C),
                fontSize = 15.sp,
            )
            Text(
                text = if (isSignUp) "Sign in." else "Sign up now.",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(role = Role.Button) { onSwitchMode(email.trim()) },
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Your account is saved only on this phone. Your password is stored as a hash, never as plain text.",
            color = Color(0xFF6E6E6E),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = Color(0xFF1C1C1C),
            title = { Text("Forgot your password?", color = Color.White) },
            text = {
                Text(
                    "This account lives only on this phone, so there is no email reset. " +
                        "You can remove the saved account and create it again with a new password.",
                    color = Color(0xFFD0D0D0),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showHelp = false
                    onForgot(email.trim())
                }) { Text("Reset account", color = NetflixRed) }
            },
            dismissButton = {
                TextButton(onClick = { showHelp = false }) { Text("Cancel", color = Color.White) }
            },
        )
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    onDone: (() -> Unit)? = null,
) {
    Column {
        TextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onDone = { onDone?.invoke() }
            ),
            trailingIcon = trailing,
            isError = error != null,
            shape = RoundedCornerShape(6.dp),
            colors = TextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = FieldGrey,
                unfocusedContainerColor = FieldGrey,
                errorContainerColor = FieldGrey,
                cursorColor = Color.White,
                focusedIndicatorColor = Color.White,
                unfocusedIndicatorColor = Color.Transparent,
                errorIndicatorColor = NetflixRed,
                focusedLabelColor = Color(0xFFB3B3B3),
                unfocusedLabelColor = Color(0xFF8C8C8C),
                errorLabelColor = Color(0xFFB3B3B3),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = error, color = NetflixRed, fontSize = 12.sp)
        }
    }
}
