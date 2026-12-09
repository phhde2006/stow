package app.zanfang.stow

import android.app.Application
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.PreferencesStore
import app.zanfang.stow.data.StowRepository
import app.zanfang.stow.widget.StowAppWidgetProvider

class StowApplication : Application() {

    lateinit var repository: StowRepository
        private set

    lateinit var preferencesStore: PreferencesStore
        private set

    lateinit var appLockStore: AppLockStore
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(this)
        appLockStore = AppLockStore(this)
        repository = StowRepository(
            baseDir = filesDir,
            onDataCommitted = {
                StowAppWidgetProvider.requestRefreshAll(this)
            }
        )
    }
}
