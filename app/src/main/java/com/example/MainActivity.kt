package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.signOut
import com.example.data.model.ThemeModePreference
import com.example.data.repository.FamilyGuardRepository
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.screens.AddChildAndQrScreen
import com.example.ui.screens.AppRestrictionsScreen
import com.example.ui.screens.LocationAndSafetyScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.ScreenTimeAndReportsScreen
import com.example.ui.screens.SettingsAndPrivacyScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.FamilyGuardTheme
import com.example.ui.viewmodel.ParentDashboardViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class ParentTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  DASHBOARD("dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
  REPORTS("reports", "Reports", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
  RULES("rules", "Controls", Icons.Rounded.Shield, Icons.Outlined.Shield),
  SAFETY("safety", "Safety", Icons.Rounded.LocationOn, Icons.Outlined.LocationOn),
  SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val context = LocalContext.current
      val prefsRepo = remember(context) { ThemePreferencesRepository(context.applicationContext) }
      val themePref by
        prefsRepo.themeMode.collectAsStateWithLifecycle(initialValue = ThemeModePreference.SYSTEM)
      val notificationsEnabled by
        prefsRepo.notificationsEnabled.collectAsStateWithLifecycle(initialValue = true)

      val darkTheme =
        when (themePref) {
          ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
          ThemeModePreference.DARK -> true
          ThemeModePreference.LIGHT -> false
        }

      FamilyGuardTheme(darkTheme = darkTheme) {
        FamilyGuardParentApp(
          themeMode = themePref,
          notificationsEnabled = notificationsEnabled,
          prefsRepo = prefsRepo,
        )
      }
    }
  }
}

@Composable
fun FamilyGuardParentApp(
  themeMode: ThemeModePreference,
  notificationsEnabled: Boolean,
  prefsRepo: ThemePreferencesRepository,
) {
  var showSplash by remember { mutableStateOf(true) }
  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  when {
    showSplash -> SplashScreen(onFinished = { showSplash = false })
    currentUser == null ->
      WelcomeAuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    else -> {
      val uid = currentUser!!.uid
      key(uid) {
        AuthenticatedParentShell(
          currentUserId = uid,
          themeMode = themeMode,
          notificationsEnabled = notificationsEnabled,
          prefsRepo = prefsRepo,
        )
      }
    }
  }
}

@Composable
private fun AuthenticatedParentShell(
  currentUserId: String,
  themeMode: ThemeModePreference,
  notificationsEnabled: Boolean,
  prefsRepo: ThemePreferencesRepository,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val snackbarHostState = remember { SnackbarHostState() }

  val viewModel: ParentDashboardViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val dbId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            ParentDashboardViewModel(FamilyGuardRepository(db), currentUserId)
          }
        },
    )

  val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
  val selectedChildId by viewModel.selectedChildId.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
  val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
  val activeQrToken by viewModel.activeQrToken.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(ParentTab.DASHBOARD) }
  var showAddChildQr by remember { mutableStateOf(false) }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  if (showAddChildQr) {
    BackHandler { showAddChildQr = false }
  } else if (currentTab != ParentTab.DASHBOARD) {
    BackHandler { currentTab = ParentTab.DASHBOARD }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavRail && !showAddChildQr) {
          NavigationBar {
            ParentTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("nav_${tab.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavRail && !showAddChildQr) {
          NavigationRail {
            ParentTab.entries.forEach { tab ->
              val selected = currentTab == tab
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = tab },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (val state = dashboardState) {
            is UiState.Loading -> {
              CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
              Text(
                text = state.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
              )
            }
            is UiState.Success -> {
              val data = state.data
              if (showAddChildQr) {
                AddChildAndQrScreen(
                  data = data,
                  activeQrToken = activeQrToken,
                  isBusy = isBusy,
                  onAddChildAndQr = viewModel::addChildAndGenerateQr,
                  onGenerateQrForChild = viewModel::generateQrForChild,
                  onRevokeToken = viewModel::revokeToken,
                  onBack = { showAddChildQr = false },
                )
              } else {
                when (currentTab) {
                  ParentTab.DASHBOARD ->
                    ParentDashboardScreen(
                      data = data,
                      selectedChildId = selectedChildId,
                      onSelectChild = viewModel::selectChild,
                      onTogglePause = viewModel::togglePause,
                      onAcknowledgeAlert = viewModel::acknowledgeAlert,
                      onNavigateAddChild = { showAddChildQr = true },
                      onNavigateReports = { currentTab = ParentTab.REPORTS },
                      onNavigateRules = { currentTab = ParentTab.RULES },
                      onNavigateSafety = { currentTab = ParentTab.SAFETY },
                    )
                  ParentTab.REPORTS ->
                    ScreenTimeAndReportsScreen(
                      data = data,
                      selectedChildId = selectedChildId,
                    )
                  ParentTab.RULES ->
                    AppRestrictionsScreen(
                      data = data,
                      selectedChildId = selectedChildId,
                      onUpdateLimits = viewModel::updateLimits,
                      onSaveAppRule = viewModel::saveAppRule,
                      onToggleRuleBlocked = viewModel::toggleRuleBlocked,
                      onDeleteRule = viewModel::deleteRule,
                    )
                  ParentTab.SAFETY ->
                    LocationAndSafetyScreen(
                      data = data,
                      selectedChildId = selectedChildId,
                      onCreateGeofence = viewModel::createGeofence,
                      onDeleteRule = viewModel::deleteRule,
                      onAcknowledgeAlert = viewModel::acknowledgeAlert,
                      onDeleteSharedMedia = viewModel::deleteSharedMedia,
                    )
                  ParentTab.SETTINGS ->
                    SettingsAndPrivacyScreen(
                      data = data,
                      themeMode = themeMode,
                      notificationsEnabled = notificationsEnabled,
                      isBusy = isBusy,
                      onThemeChange = { mode -> scope.launch { prefsRepo.setThemeMode(mode) } },
                      onNotificationsToggle = { enabled ->
                        scope.launch { prefsRepo.setNotificationsEnabled(enabled) }
                      },
                      onUpdateFamilyName = viewModel::updateFamilyName,
                      onSignOut = { signOut(credentialManager, scope) },
                      onDeleteAccount = {
                        viewModel.deleteAccount(data.family?.id) {
                          signOut(credentialManager, scope)
                        }
                      },
                    )
                }
              }
            }
          }
        }
      }
    }
  }
}
