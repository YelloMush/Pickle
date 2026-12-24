package io.github.yellomush.pickle.ui.permission

import io.github.yellomush.pickle.ui.components.LocalBottomBarInset
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.yellomush.pickle.R

private enum class MicPermission { Granted, NotRequested, Denied, PermanentlyDenied }

/**
 * Shows [content] only when RECORD_AUDIO is granted; otherwise an explanation screen.
 *
 * Android has no API for "permanently denied". The standard inference: after we have asked at
 * least once, a denial with shouldShowRequestPermissionRationale == false means the system will
 * no longer show the dialog, so the only way forward is the app's settings page.
 * State is re-checked on every ON_RESUME, so returning from Settings unlocks the tuner immediately.
 */
@Composable
fun PermissionGate(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var granted by remember { mutableStateOf(context.hasMicPermission()) }
    var showRationale by remember { mutableStateOf(activity.shouldShowMicRationale()) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        granted = result
        askedOnce = true
        showRationale = activity.shouldShowMicRationale()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = context.hasMicPermission()
        showRationale = activity.shouldShowMicRationale()
    }

    val status = when {
        granted -> MicPermission.Granted
        !askedOnce -> MicPermission.NotRequested
        showRationale -> MicPermission.Denied
        else -> MicPermission.PermanentlyDenied
    }

    when (status) {
        MicPermission.Granted -> content()
        MicPermission.NotRequested -> PermissionMessage(
            modifier, R.string.perm_title, R.string.perm_body, R.string.perm_allow,
        ) { launcher.launch(Manifest.permission.RECORD_AUDIO) }
        MicPermission.Denied -> PermissionMessage(
            modifier, R.string.perm_denied_title, R.string.perm_denied_body, R.string.retry,
        ) { launcher.launch(Manifest.permission.RECORD_AUDIO) }
        MicPermission.PermanentlyDenied -> PermissionMessage(
            modifier, R.string.perm_blocked_title, R.string.perm_blocked_body, R.string.perm_open_settings,
        ) { context.openAppSettings() }
    }
}

@Composable
private fun PermissionMessage(
    modifier: Modifier,
    @StringRes title: Int,
    @StringRes body: Int,
    @StringRes action: Int,
    onAction: () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(bottom = LocalBottomBarInset.current).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onAction) { Text(stringResource(action)) }
    }
}

private fun Context.hasMicPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private fun Activity?.shouldShowMicRationale(): Boolean =
    this != null && ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
