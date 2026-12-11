package app.zanfang.stow

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.ui.ComposerDraftViewModel
import app.zanfang.stow.ui.MainRoute
import app.zanfang.stow.ui.StowMainScreen
import app.zanfang.stow.ui.components.ImageMemoryCache
import app.zanfang.stow.ui.state.PendingRouteCommand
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

class VaultSessionViewModel : ViewModel() {
    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    fun unlockVault() {
        _isVaultUnlocked.value = true
    }

    fun lockVault() {
        if (_isVaultUnlocked.value) {
            _isVaultUnlocked.value = false
            ImageMemoryCache.clear()
        }
    }
}

class MainActivity : ComponentActivity() {

    private val routeViewModel: MainRouteViewModel by viewModels()
    private val composerDraftViewModel: ComposerDraftViewModel by viewModels()
    private val vaultSessionViewModel: VaultSessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            dispatchRouteIntent(intent)
        }

        val app = application as StowApplication
        setContent {
            StowTheme {
                val pendingRoute by routeViewModel.pendingRoute.collectAsState()
                val lockConfig by app.appLockStore.configFlow.collectAsState(initial = AppLockConfig())
                val isVaultUnlocked by vaultSessionViewModel.isVaultUnlocked.collectAsState()

                StowMainScreen(
                    repository = app.repository,
                    preferencesStore = app.preferencesStore,
                    appLockStore = app.appLockStore,
                    lockConfig = lockConfig,
                    isVaultUnlocked = isVaultUnlocked,
                    composerDraftViewModel = composerDraftViewModel,
                    pendingRoute = pendingRoute,
                    onRouteConsumed = routeViewModel::consume,
                    onVaultUnlocked = vaultSessionViewModel::unlockVault,
                    onVaultLocked = vaultSessionViewModel::lockVault
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            vaultSessionViewModel.lockVault()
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
