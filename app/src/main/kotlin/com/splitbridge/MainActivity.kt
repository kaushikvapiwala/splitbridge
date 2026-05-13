package com.splitbridge

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.splitbridge.core.ServiceLocator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ServiceLocator.init(applicationContext)
    handleOAuthRedirect(intent)
    setContent { SplitBridgeApp() }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleOAuthRedirect(intent)
  }

  private fun handleOAuthRedirect(intent: Intent?) {
    val data = intent?.data ?: return
    lifecycleScope.launch {
      val handled = ServiceLocator.oauthManager.handleRedirect(data)
      if (handled) {
        Toast.makeText(this@MainActivity, "Account connected", Toast.LENGTH_SHORT).show()
      }
    }
  }
}
