package app.zanfang.stow.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.stowPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "stow_user_prefs"
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val DEFAULT_RETENTION = stringPreferencesKey("default_retention")
        val ARCHIVE_RETENTION = stringPreferencesKey("archive_retention")
    }

    val defaultRetentionFlow: Flow<RetentionPolicy> =
        context.stowPreferencesDataStore.data.map { prefs ->
            val raw = prefs[Keys.DEFAULT_RETENTION]
            RetentionPolicy.entries.firstOrNull { it.name == raw } ?: RetentionPolicy.HOURS_24
        }

    val archiveRetentionFlow: Flow<ArchiveRetentionPolicy> =
        context.stowPreferencesDataStore.data.map { prefs ->
            val raw = prefs[Keys.ARCHIVE_RETENTION]
            ArchiveRetentionPolicy.entries.firstOrNull { it.name == raw } ?: ArchiveRetentionPolicy.DAYS_7
        }

    suspend fun setDefaultRetention(policy: RetentionPolicy) {
        context.stowPreferencesDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_RETENTION] = policy.name
        }
    }

    suspend fun setArchiveRetention(policy: ArchiveRetentionPolicy) {
        context.stowPreferencesDataStore.edit { prefs ->
            prefs[Keys.ARCHIVE_RETENTION] = policy.name
        }
    }
}
