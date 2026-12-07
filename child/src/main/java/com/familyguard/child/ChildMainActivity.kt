package com.familyguard.child

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.familyguard.child.data.ChildPairingState
import com.familyguard.child.data.ChildPairingStore
import com.familyguard.child.data.ChildQrPayload
import com.familyguard.child.data.ChildRepository
import com.familyguard.child.telemetry.ChildSyncWorker
import com.familyguard.child.telemetry.UsageTelemetryCollector
import com.familyguard.child.ui.ChildDashboardScreen
import com.familyguard.child.ui.ChildPermissionsAndPrivacyScreen
import com.familyguard.child.ui.ChildShareAndLocationScreen
import com.familyguard.child.ui.ChildWelcomeScreen
import com.familyguard.child.ui.EnrollmentVerificationScreen
import com.familyguard.child.ui.QrScannerScreen
import com.familyguard.child.ui.theme.FamilyGuardChildTheme
import kotlinx.coroutines.launch

enum class ChildTab(val label: String) {
  HOME("Home"),
  SHARE("Share"),
  PRIVACY("Privacy"),
}

class ChildMainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      FamilyGuardChildTheme {
        FamilyGuardChildRoot()
      }
    }
  }
}

@Composable
private fun FamilyGuardChildRoot() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val pairingStore = remember(context) { ChildPairingStore(context.applicationContext) }
  val repository = remember(context) { ChildRepository(context.applicationContext) }
  val pairing by pairingStore.pairingState.collectAsStateWithLifecycle(initialValue = ChildPairingState())
  val rules by
    remember(pairing) { repository.observeChildRules(pairing) }
      .collectAsStateWithLifecycle(initialValue = emptyList())

  val snackbarHostState = remember { SnackbarHostState() }
  var showScanner by remember { mutableStateOf(false) }
  var pendingQrPayload by remember { mutableStateOf<ChildQrPayload?>(null) }
  var enrollmentBusy by remember { mutableStateOf(false) }
  var enrollmentError by remember { mutableStateOf<String?>(null) }
  var currentTab by remember { mutableStateOf(ChildTab.HOME) }
  var usageItems by remember { mutableStateOf(UsageTelemetryCollector.collectTodayUsage(context)) }

  LaunchedEffect(pairing.isPaired) {
    if (pairing.isPaired) {
      ChildSyncWorker.schedule(context.applicationContext)
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    bottomBar = {
      if (pairing.isPaired) {
        NavigationBar {
          NavigationBarItem(
            selected = currentTab == ChildTab.HOME,
            onClick = { currentTab = ChildTab.HOME },
            icon = { Icon(Icons.Rounded.Dashboard, contentDescription = "Home") },
            label = { Text(ChildTab.HOME.label) },
          )
          NavigationBarItem(
            selected = currentTab == ChildTab.SHARE,
            onClick = { currentTab = ChildTab.SHARE },
            icon = { Icon(Icons.Rounded.LocationOn, contentDescription = "Share") },
            label = { Text(ChildTab.SHARE.label) },
          )
          NavigationBarItem(
            selected = currentTab == ChildTab.PRIVACY,
            onClick = { currentTab = ChildTab.PRIVACY },
            icon = { Icon(Icons.Rounded.PrivacyTip, contentDescription = "Privacy") },
            label = { Text(ChildTab.PRIVACY.label) },
          )
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      when {
        !pairing.isPaired && pendingQrPayload != null -> {
          EnrollmentVerificationScreen(
            payload = pendingQrPayload!!,
            isBusy = enrollmentBusy,
            errorMessage = enrollmentError,
            onConfirmConnect = {
              scope.launch {
                enrollmentBusy = true
                enrollmentError = null
                repository
                  .redeemEnrollmentAndConnect(pendingQrPayload!!, pairingStore)
                  .onSuccess { msg ->
                    enrollmentBusy = false
                    pendingQrPayload = null
                    showScanner = false
                    snackbarHostState.showSnackbar(msg)
                  }
                  .onFailure { err ->
                    enrollmentBusy = false
                    enrollmentError = err.localizedMessage ?: "Enrollment failed"
                  }
              }
            },
            onCancel = {
              pendingQrPayload = null
              showScanner = true
            },
          )
        }

        !pairing.isPaired && showScanner -> {
          QrScannerScreen(
            onQrScanned = { raw ->
              repository
                .parseQrPayload(raw)
                .onSuccess { parsed ->
                  pendingQrPayload = parsed
                  showScanner = false
                }
                .onFailure { err ->
                  scope.launch {
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Invalid QR code")
                  }
                }
            },
            onBack = { showScanner = false },
          )
        }

        !pairing.isPaired -> {
          ChildWelcomeScreen(onStartQrScan = { showScanner = true })
        }

        else -> {
          when (currentTab) {
            ChildTab.HOME ->
              ChildDashboardScreen(
                pairing = pairing,
                rules = rules,
                usageItems = usageItems,
                onSyncNow = {
                  scope.launch {
                    usageItems = UsageTelemetryCollector.collectTodayUsage(context)
                    repository
                      .syncTelemetryNow(pairing, pairingStore)
                      .onSuccess { snackbarHostState.showSnackbar("Synced with Parent") }
                      .onFailure {
                        snackbarHostState.showSnackbar(it.localizedMessage ?: "Sync skipped")
                      }
                  }
                },
                onOpenPermissions = { currentTab = ChildTab.PRIVACY },
              )
            ChildTab.SHARE ->
              ChildShareAndLocationScreen(
                pairing = pairing,
                onToggleLocationSharing = { enabled ->
                  scope.launch { pairingStore.setLocationSharingEnabled(enabled) }
                },
                onSharePhoto = { uri, title, caption ->
                  scope.launch {
                    repository
                      .shareSelectedPhoto(pairing, uri, title, caption)
                      .onSuccess {
                        snackbarHostState.showSnackbar("Shared photo with your family!")
                      }
                      .onFailure {
                        snackbarHostState.showSnackbar(
                          it.localizedMessage ?: "Photo share requires Firebase Storage enabled"
                        )
                      }
                  }
                },
              )
            ChildTab.PRIVACY ->
              ChildPermissionsAndPrivacyScreen(
                onUnpair = { scope.launch { pairingStore.clearPairing() } }
              )
          }
        }
      }
    }
  }
}
