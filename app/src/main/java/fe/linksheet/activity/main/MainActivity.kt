package fe.linksheet.activity.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.collection.valueIterator
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import app.linksheet.feature.remoteconfig.ui.RemoteConfigDialogLauncher
import app.linksheet.util.buildconfig.StaticBuildInfo
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.composekit.preference.collectAsStateWithLifecycle
import fe.linksheet.activity.UiEventReceiverBaseComponentActivity
import fe.linksheet.activity.util.NavGraphDebugState
import fe.linksheet.activity.util.UiEvent
import fe.linksheet.composable.page.settings.about.UpdateSheetHost
import fe.linksheet.composable.ui.BoxAppHost
import fe.linksheet.extension.compose.AddIntentDeepLinkHandler
import fe.linksheet.extension.compose.ObserveDestination
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.update.OPEN_UPDATE_SHEET_EXTRA
import fe.linksheet.module.update.UpdateManager
import fe.linksheet.module.viewmodel.MainViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject


class MainActivity : UiEventReceiverBaseComponentActivity(), KoinComponent {
    private val viewModel by viewModel<MainViewModel>()
    private val updateManager: UpdateManager by inject()
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.preferenceRepository.put(AppPreferences.updateNotificationPermissionAsked, true)
    }

    @SuppressLint("RestrictedApi")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Logger("MainActivity").info("settings opened")
        handleUpdateIntent(intent)

        setContent(edgeToEdge = true) {
            BoxAppHost(updateEdgeToEdge = ::enableEdgeToEdge) {
                val snackbarHostState = remember { SnackbarHostState() }
                val navController = rememberNavController()

                LaunchedEffect(key1 = Unit) {
                    val preferences = viewModel.preferenceRepository
                    if (!preferences.get(AppPreferences.updateNotificationPermissionAsked) &&
                        preferences.get(AppPreferences.updateAutoCheck) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        preferences.put(AppPreferences.updateNotificationPermissionAsked, true)
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val uiEvent by events.collectAsStateWithLifecycle()
                LaunchedEffect(key1 = uiEvent) {
                    uiEvent?.let {
                        when (it) {
                            is UiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(message = it.text)
                            is UiEvent.NavigateTo -> navController.navigate(it.route)
                        }
                    }
                }

                AddIntentDeepLinkHandler(navController = navController)
                RemoteConfigDialogLauncher(useCase = viewModel.remoteConfigUseCase)

                if (StaticBuildInfo.IsDebug) {
                    navController.ObserveDestination { _, destination, args ->
                        viewModel.enqueueNavEvent(destination, args)
                    }
                }

                MainNavHost(
                    navController = navController,
                    navigate = { navController.navigate(it) },
                    navigateNew = { navController.navigate(it) },
                    onBackPressed = { navController.popBackStack() }
                )

                if (StaticBuildInfo.IsDebug) {
                    LaunchedEffect(key1 = Unit) {
                        val graphNodes = navController.graph.nodes.valueIterator().asSequence().toList()
                        publishDebugState(NavGraphDebugState(navController::findDestination, graphNodes))
                    }
                }

                SnackbarHost(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding(),
                    hostState = snackbarHostState
                )

                UpdateSheetHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateIntent(intent)
    }

    private fun handleUpdateIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(OPEN_UPDATE_SHEET_EXTRA, false) == true) {
            intent.removeExtra(OPEN_UPDATE_SHEET_EXTRA)
            updateManager.requestOpenSheet()
        }
    }

    override fun onResume() {
        super.onResume()
        updateManager.retryInstallAfterPermission()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus) {
            viewModel.clipboardUseCase.refresh()
        }
    }
}
