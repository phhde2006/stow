package app.zanfang.stow

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import app.zanfang.stow.ui.AppLockGateScreen
import app.zanfang.stow.ui.ComposerDraftViewModel
import app.zanfang.stow.ui.MainRoute
import app.zanfang.stow.ui.PendingRouteCommand
import app.zanfang.stow.ui.StowMainScreen
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainRouteViewModel : ViewModel() {
    private val _pendingRoute = MutableStateFlow<PendingRouteCommand?>(null)
    val pendingRoute: StateFlow<PendingRouteCommand?> = _pendingRoute.asStateFlow()

    fun enqueue(action: String, itemId: String?) {
        _pendingRoute.value = PendingRouteCommand(
            id = System.nanoTime(),
            action = action,
            itemId = itemId
        )
    }

    fun consume(commandId: Long) {
        if (_pendingRoute.value?.id == commandId) {
            _pendingRoute.value = null
        }
    }
}

class AppLockSessionViewModel : ViewModel() {
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _pendingResetNotice = MutableStateFlow(false)
    val pendingResetNotice: StateFlow<Boolean> = _pendingResetNotice.asStateFlow()

    fun unlock() {
        _isUnlocked.value = true
    }

    fun unlockAfterReset() {
        _isUnlocked.value = true
        _pendingResetNotice.value = true
    }

    fun consumeResetNotice() {
        _pendingResetNotice.value = false
    }

    fun lock() {
        _isUnlocked.value = false
    }
}

class MainActivity : ComponentActivity() {

    private val routeViewModel: MainRouteViewModel by viewModels()
    private val composerDraftViewModel: ComposerDraftViewModel by viewModels()
    private val lockSessionViewModel: AppLockSessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            dispatchRouteIntent(intent)
        }

        val app = application as StowApplication
        setContent {
            StowTheme {
                val colors = LocalStowColors.current
                val pendingRoute by routeViewModel.pendingRoute.collectAsState()
                val lockConfig by app.appLockStore.configFlow.collectAsState(initial = null)
                val isUnlocked by lockSessionViewModel.isUnlocked.collectAsState()
                val pendingResetNotice by lockSessionViewModel.pendingResetNotice.collectAsState()

                val resolvedConfig = lockConfig
                when {
                    resolvedConfig == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.canvasBackground)
                        )
                    }
                    resolvedConfig.isValidConfigured && !isUnlocked -> {
                        AppLockGateScreen(
                            config = resolvedConfig,
                            appLockStore = app.appLockStore,
                            onUnlocked = lockSessionViewModel::unlock,
                            onPasswordResetAndUnlocked = lockSessionViewModel::unlockAfterReset
                        )
                    }
                    else -> {
                        StowMainScreen(
                            repository = app.repository,
                            preferencesStore = app.preferencesStore,
                            appLockStore = app.appLockStore,
                            lockConfig = resolvedConfig,
                            composerDraftViewModel = composerDraftViewModel,
                            pendingRoute = pendingRoute,
                            onRouteConsumed = routeViewModel::consume,
                            onLockNow = lockSessionViewModel::lock,
                            onLockEnabledInSession = lockSessionViewModel::unlock,
                            pendingPasswordResetNotice = pendingResetNotice,
                            onPasswordResetNoticeConsumed = lockSessionViewModel::consumeResetNotice
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            lockSessionViewModel.lock()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchRouteIntent(intent)
    }

    private fun dispatchRouteIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            MainRoute.ACTION_OPEN_ACTIVE,
            MainRoute.ACTION_OPEN_COMPOSER,
            MainRoute.ACTION_OPEN_SHORTCUT -> {
                routeViewModel.enqueue(
                    action = action,
                    itemId = intent.getStringExtra(MainRoute.EXTRA_ITEM_ID)
                )
            }
        }
    }
}
