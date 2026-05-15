package com.splitbridge.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitbridge.auth.OAuthProvider
import com.splitbridge.core.ServiceLocator
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(onContinue: () -> Unit) {
  val context = LocalContext.current
  val services = ServiceLocator
  services.init(context.applicationContext)

  val ynabToken by services.settingsStore.ynabToken.collectAsState(initial = null)
  val splitwiseToken by services.settingsStore.splitwiseAccessToken.collectAsState(initial = null)

  var status by remember { mutableStateOf("") }
  val scope = rememberCoroutineScope()

  val ynabConnected = !ynabToken.isNullOrBlank()
  val splitwiseConnected = !splitwiseToken.isNullOrBlank()

  // Automatically advance when both are connected
  LaunchedEffect(ynabConnected, splitwiseConnected) {
    if (ynabConnected && splitwiseConnected) {
      onContinue()
    }
  }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(40.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(
      text = "SplitBridge",
      style = MaterialTheme.typography.headlineLarge,
      fontWeight = FontWeight.ExtraBold,
      color = MaterialTheme.colorScheme.primary
    )
    
    Spacer(modifier = Modifier.height(48.dp))

    // Step 1: YNAB
    Button(
      modifier = Modifier.fillMaxWidth(),
      enabled = !ynabConnected,
      onClick = {
        scope.launch {
          runCatching { services.oauthManager.authorizationUri(OAuthProvider.YNAB) }
            .onSuccess { uri -> context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { status = it.message ?: "Unable to start YNAB authorization." }
        }
      },
      colors = if (ynabConnected) {
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
      } else {
        ButtonDefaults.buttonColors()
      }
    ) {
      if (ynabConnected) {
        Icon(Icons.Default.CheckCircle, contentDescription = null)
        Spacer(Modifier.padding(4.dp))
        Text("YNAB Connected")
      } else {
        Text("Sign in to YNAB")
      }
    }

    // Step 2: Splitwise (only visible after YNAB)
    if (ynabConnected) {
      Spacer(modifier = Modifier.height(16.dp))
      Button(
        modifier = Modifier.fillMaxWidth(),
        enabled = !splitwiseConnected,
        onClick = {
          scope.launch {
            runCatching { services.oauthManager.authorizationUri(OAuthProvider.SPLITWISE) }
              .onSuccess { uri -> context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
              .onFailure { status = it.message ?: "Unable to start Splitwise authorization." }
          }
        },
        colors = if (splitwiseConnected) {
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
          )
        } else {
          ButtonDefaults.buttonColors()
        }
      ) {
        if (splitwiseConnected) {
          Icon(Icons.Default.CheckCircle, contentDescription = null)
          Spacer(Modifier.padding(4.dp))
          Text("Splitwise Connected")
        } else {
          Text("Sign in to Splitwise")
        }
      }
    }

    if (status.isNotBlank()) {
      Spacer(modifier = Modifier.height(24.dp))
      Text(
        text = status,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}
