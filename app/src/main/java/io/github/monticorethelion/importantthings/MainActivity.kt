package io.github.monticorethelion.importantthings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {
    /** Tab requested by a notification tap; read once by the main screen. */
    var requestedTab by mutableStateOf<String?>(null)

    /** While the Edit dialog is open. A requested tab waits, because opening it would drop what you typed. */
    var editing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notify.createChannels(this)
        // Only on a fresh start: after a rotation the old tap has been handled already.
        if (savedInstanceState == null) requestedTab = intent?.getStringExtra(EXTRA_TAB)
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_TAB)?.let { requestedTab = it }
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val TAB_REMINDERS = "reminders"
    }
}

@Composable
fun App() {
    val auth = remember { Firebase.auth }
    var user by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signOut: () -> Unit = { scope.launch { signOut(context) } }

    val current = user
    val email = current?.email?.lowercase()
    if (current == null || email == null) {
        SignInScreen()
        return
    }
    val repo = remember { Repo() }
    var attempt by remember { mutableIntStateOf(0) } // "Try again" starts a new connection
    val access by key(email, attempt) {
        remember { repo.accessFlow(email) }.collectAsStateWithLifecycle(initialValue = Access.Checking)
    }
    when (val a = access) {
        Access.Checking -> CenteredColumn { CircularProgressIndicator() }
        Access.Denied -> NotAllowedScreen(email, signOut)
        is Access.Error -> CenteredColumn {
            Text("Can't load your lists. ${a.message}", textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { attempt++ }) { Text("Try again") }
            OutlinedButton(onClick = signOut) { Text("Sign out") }
        }
        is Access.Granted -> MainScreen(
            repo = repo,
            me = email,
            partner = a.emails.firstOrNull { it != email },
            myName = current.displayName?.substringBefore(" ")?.ifBlank { null }
                ?: email.substringBefore("@"),
            onSignOut = signOut,
        )
    }
}

@Composable
private fun SignInScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    CenteredColumn {
        Illustration(Modifier.size(200.dp, 175.dp))
        Spacer(Modifier.height(16.dp))
        Text("Important Things", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Sign in with your Google account to see your lists.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                error = null
                scope.launch {
                    error = signInWithGoogle(context)
                    busy = false
                }
            },
        ) { Text(if (busy) "Signing in…" else "Sign in with Google") }
        error?.let {
            Spacer(Modifier.height(16.dp))
            Text(
                it,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun NotAllowedScreen(email: String, onSignOut: () -> Unit) {
    CenteredColumn {
        Text("$email isn't allowed to use this app.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Ask whoever set it up to add this address, or use another account.", textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onSignOut) { Text("Use another account") }
    }
}

@Composable
private fun CenteredColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

private const val SIGN_IN_FAILED = "Couldn't sign in. Check your connection and try again."

/** Returns an error message, or null on success or if the user cancelled. */
private suspend fun signInWithGoogle(context: Context): String? = try {
    val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(context).getCredential(context, request).credential
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        null
    } else {
        SIGN_IN_FAILED
    }
} catch (e: GetCredentialCancellationException) {
    null
} catch (e: NoCredentialException) {
    "There's no Google account on this phone yet. Add one in the phone's settings, then try again."
} catch (e: Exception) {
    Log.w("ImportantThings", "Sign-in failed", e)
    SIGN_IN_FAILED
}

private suspend fun signOut(context: Context) {
    Firebase.auth.signOut()
    kotlinx.coroutines.withContext(alarmWork) { Alarms.clearAll(context) }
    runCatching { ListsWidget.clear(context) }
    runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
}
