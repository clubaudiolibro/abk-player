package voice.features.settings.views

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import voice.core.strings.R as StringsR
import voice.features.settings.R
import voice.features.settings.diario.DiarioSignIn
import voice.features.settings.diario.DiarioSync

@Composable
internal fun DiarioSection(
  sync: DiarioSync,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val diario by sync.state.collectAsState(initial = null)
  var signingIn by rememberSaveable { mutableStateOf(false) }
  var disconnecting by rememberSaveable { mutableStateOf(false) }
  val updated = stringResource(R.string.diario_updated)
  val failed = stringResource(R.string.diario_failed)
  val current = diario ?: return
  if (signingIn) {
    SignInDialog(
      email = current.email.orEmpty(),
      onSignIn = { email, password -> sync.signIn(email, password) },
      onDone = {
        signingIn = false
        scope.launch { snackbarHostState.showSnackbar(updated) }
      },
      onDismiss = { signingIn = false },
    )
  }
  if (disconnecting) {
    AlertDialog(
      onDismissRequest = { disconnecting = false },
      title = { Text(stringResource(R.string.diario_disconnect)) },
      text = { Text(stringResource(R.string.diario_disconnect_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            disconnecting = false
            scope.launch { sync.disconnect() }
          },
        ) {
          Text(stringResource(R.string.diario_disconnect))
        }
      },
      dismissButton = {
        TextButton(onClick = { disconnecting = false }) {
          Text(stringResource(StringsR.string.common_dialog_cancel))
        }
      },
    )
  }
  SettingsIsland(modifier = modifier, title = stringResource(R.string.diario_title)) {
    when {
      current.connected -> {
        val fetched = current.fetchedAtMillis
        IslandRow(
          title = stringResource(R.string.diario_update_now),
          onClick = {
            scope.launch {
              snackbarHostState.showSnackbar(if (sync.updateNow()) updated else failed)
            }
          },
          summary =
            if (fetched != null) {
              { Text(stringResource(R.string.diario_updated_at, formatDateTime(fetched))) }
            } else {
              null
            },
        )
        IslandRow(
          title = stringResource(R.string.diario_disconnect),
          onClick = { disconnecting = true },
        )
      }
      current.signedOut ->
        IslandRow(
          title = stringResource(R.string.diario_sign_in),
          onClick = { signingIn = true },
          summary = { Text(stringResource(R.string.diario_signed_out)) },
        )
      else ->
        IslandRow(
          title = stringResource(R.string.diario_sign_in),
          onClick = { signingIn = true },
          summary = { Text(stringResource(R.string.diario_connect_summary)) },
        )
    }
  }
}

@Composable
private fun SignInDialog(
  email: String,
  onSignIn: suspend (String, String) -> DiarioSignIn,
  onDone: () -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var address by rememberSaveable { mutableStateOf(email) }
  var password by remember { mutableStateOf("") }
  var working by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<DiarioSignIn?>(null) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.diario_title)) },
    text = {
      Column {
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text(stringResource(R.string.diario_email)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text(stringResource(R.string.diario_password)) },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        val error =
          when (result) {
            DiarioSignIn.WrongCredentials -> stringResource(R.string.diario_wrong_credentials)
            DiarioSignIn.Failed -> stringResource(R.string.diario_failed)
            DiarioSignIn.Done,
            null -> null
          }
        if (error != null) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = !working && address.isNotBlank() && password.isNotEmpty(),
        onClick = {
          working = true
          scope.launch {
            val signIn = onSignIn(address, password)
            working = false
            if (signIn == DiarioSignIn.Done) onDone() else result = signIn
          }
        },
      ) {
        Text(stringResource(R.string.diario_sign_in))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(StringsR.string.common_dialog_cancel))
      }
    },
  )
}

@Composable
private fun formatDateTime(millis: Long): String =
  DateUtils.formatDateTime(
    LocalContext.current,
    millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME,
  )
