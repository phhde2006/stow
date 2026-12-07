package app.zanfang.stow.ui

import android.content.Context
import android.content.Intent
import app.zanfang.stow.MainActivity

object MainRoute {
    const val ACTION_OPEN_ACTIVE = "app.zanfang.stow.action.OPEN_ACTIVE"
    const val ACTION_OPEN_COMPOSER = "app.zanfang.stow.action.OPEN_COMPOSER"
    const val ACTION_OPEN_SHORTCUT = "app.zanfang.stow.action.OPEN_SHORTCUT"
    const val EXTRA_ITEM_ID = "extra_item_id"

    fun openActiveIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_ACTIVE
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    fun openComposerIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_COMPOSER
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    fun openShortcutIntent(context: Context, itemId: String?): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = if (itemId.isNullOrBlank()) ACTION_OPEN_ACTIVE else ACTION_OPEN_SHORTCUT
            if (!itemId.isNullOrBlank()) {
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
}
